package com.fitness.nosql_lab1.db.db_services;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.KeyValue;
import io.etcd.jetcd.Lease;
import io.etcd.jetcd.op.Cmp;
import io.etcd.jetcd.op.CmpTarget;
import io.etcd.jetcd.op.Op;
import io.etcd.jetcd.options.DeleteOption;
import io.etcd.jetcd.options.PutOption;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutionException;

@Service
@RequiredArgsConstructor
public class EtcdService {

    private final KV kvClient;
    private final Lease leaseClient;

    private ByteSequence toBytes(String value) {
        return ByteSequence.from(value, StandardCharsets.UTF_8);
    }

    public void put(String key, String value) {
        execute(() -> kvClient.put(toBytes(key), toBytes(value)).get());
    }

    public String get(String key) {
        return execute(() -> {
            List<KeyValue> values = kvClient.get(toBytes(key)).get().getKvs();
            return values.isEmpty() ? null : values.get(0).getValue().toString(StandardCharsets.UTF_8);
        });
    }

    public void delete(String key) {
        execute(() -> kvClient.delete(toBytes(key)).get());
    }

    public void deleteByPrefix(String prefix) {
        execute(() -> {
            DeleteOption deleteOption = DeleteOption.builder()
                    .isPrefix(true)
                    .build();
            kvClient.delete(toBytes(prefix), deleteOption).get();
        });
    }

    public void putTemporary(String key, String value, long ttlSeconds) {
        execute(() -> {
            long leaseId = leaseClient.grant(ttlSeconds).get().getID();
            PutOption option = PutOption.builder().withLeaseId(leaseId).build();
            kvClient.put(toBytes(key), toBytes(value), option).get();
        });
    }

    public int processCounter(String key, long ttlSeconds, int limit, boolean reset) {
        if (reset) {
            delete(key);
            return 0;
        }

        ByteSequence byteKey = toBytes(key);

        for (int attempt = 0; attempt < 5; attempt++) {
            String stringValue = get(key);
            int currValue = (stringValue == null) ? 0 : Integer.parseInt(stringValue);

            if (currValue >= limit) {
                return limit;
            }

            int newValue = currValue + 1;

            boolean success = execute(() -> {
                long leaseId = leaseClient.grant(ttlSeconds).get().getID();
                PutOption putOption = PutOption.builder().withLeaseId(leaseId).build();

                Cmp condition = (currValue == 0)
                        ? new Cmp(byteKey, Cmp.Op.EQUAL, CmpTarget.version(0))
                        : new Cmp(byteKey, Cmp.Op.EQUAL, CmpTarget.value(toBytes(String.valueOf(currValue))));

                boolean committed = kvClient.txn()
                        .If(condition)
                        .Then(Op.put(byteKey, toBytes(String.valueOf(newValue)), putOption))
                        .commit()
                        .get()
                        .isSucceeded();

                if (!committed) {
                    leaseClient.revoke(leaseId);
                }
                return committed;
            });

            if (success) {
                return newValue;
            }
        }
        return -1;
    }

    @FunctionalInterface
    private interface EtcdCallable<T> {
        T call() throws ExecutionException, InterruptedException;
    }

    @FunctionalInterface
    private interface EtcdRunnable {
        void run() throws ExecutionException, InterruptedException;
    }

    private <T> T execute(EtcdCallable<T> action) {
        try {
            return action.call();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("поток прерван при обращении к etcd", e);
        } catch (ExecutionException e) {
            throw new RuntimeException("ошибка при выполнении операции в etcd", e);
        }
    }

    private void execute(EtcdRunnable action) {
        execute(() -> {
            action.run();
            return null;
        });
    }
}
