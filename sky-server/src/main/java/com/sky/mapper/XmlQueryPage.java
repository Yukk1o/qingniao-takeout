package com.sky.mapper;

import com.mybatisflex.core.paginate.Page;

final class XmlQueryPage {

    private XmlQueryPage() {
    }

    static <T> Page<T> of(int pageNumber, int pageSize) {
        if (pageNumber > 0 && pageSize > 0) {
            return Page.of(pageNumber, pageSize);
        }

        // Keep the existing count-only response for omitted or non-positive pagination parameters.
        return new Page<>(1, 1) {
            @Override
            public boolean hasRecords() {
                return false;
            }
        };
    }
}
