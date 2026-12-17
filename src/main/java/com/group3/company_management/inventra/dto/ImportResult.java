package com.group3.company_management.inventra.dto;

import java.util.List;

/** Kết quả import: hoặc lưu toàn bộ, hoặc trả danh sách lỗi theo dòng và không lưu gì. */
public record ImportResult(int savedCount, List<String> errors) {
    public boolean success() {
        return errors.isEmpty();
    }
}
