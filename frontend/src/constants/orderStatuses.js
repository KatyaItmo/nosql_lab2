export const ORDER_STATUS_LABELS = {
    '': 'все статусы',
    NEW: 'ожидает подтверждения',
    CONFIRMED: 'подтвержден',
    ACCEPTED: 'принят модератором',
    REJECTED: 'отклонен',
    DELETED: 'отменен',
};

export const USER_STATUS_FILTERS = ['', 'NEW', 'CONFIRMED', 'ACCEPTED', 'REJECTED', 'DELETED'];

export const MODERATOR_STATUS_FILTERS = ['', 'CONFIRMED', 'NEW', 'ACCEPTED', 'REJECTED', 'DELETED'];

export const getStatusLabel = (status) => ORDER_STATUS_LABELS[status] || status;
