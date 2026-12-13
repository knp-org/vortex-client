import React from 'react';
import { useParams } from 'react-router-dom';
import { MainLayout } from '@/app/layout/MainLayout';
import { ReadingListIndex } from './ReadingListIndex';
import { ReadingListView } from './ReadingListView';

/** Route screen for `/reading-lists` and `/reading-lists/:id`. */
export const ReadingLists: React.FC = () => {
    const { id } = useParams<{ id?: string }>();
    return (
        <MainLayout>
            {id ? <ReadingListView id={Number(id)} /> : <ReadingListIndex />}
        </MainLayout>
    );
};
