package com.fitness.nosql_lab1.db.repos;

import com.fitness.nosql_lab1.db.db_services.CouchDbService;
import com.fitness.nosql_lab1.db.db_services.data.CouchResponse;
import com.fitness.nosql_lab1.objects.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class UserDao {

    private static final String ID_PREFIX = "user:";

    private final CouchDbService couchDbService;

    public String buildId(String username) {
        return username.startsWith(ID_PREFIX) ? username : ID_PREFIX + username;
    }

    public User create(User user, int node) {
        if (user.getId() == null) {
            user.setId(buildId(user.getUsername()));
        }

        CouchResponse.DocActionResult result = couchDbService.save(user.getId(), user, node);
        user.setRev(result.getRev());
        return user;
    }

    public Optional<User> findById(String idOrUsername, int node) {
        String docId = buildId(idOrUsername);
        return couchDbService.findById(docId, User.class, false, node);
    }
}
