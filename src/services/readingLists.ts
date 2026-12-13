import { api } from '@/shared/api';
import type { ReadingList, ReadingListDetail } from '@/types';

export const readingListService = {
    list: () => api.get<ReadingList[]>('/me/reading-lists'),
    get: (id: number) => api.get<ReadingListDetail>(`/me/reading-lists/${id}`),
    create: (name: string) => api.post<ReadingList>('/me/reading-lists', { name }),
    rename: (id: number, name: string) => api.put(`/me/reading-lists/${id}`, { name }),
    remove: (id: number) => api.del(`/me/reading-lists/${id}`),
    addItem: (id: number, itemId: number) => api.post(`/me/reading-lists/${id}/items`, { item_id: itemId }),
    removeItem: (id: number, itemId: number) => api.del(`/me/reading-lists/${id}/items/${itemId}`),
    reorder: (id: number, itemIds: number[]) => api.put(`/me/reading-lists/${id}/items`, { item_ids: itemIds }),
};
