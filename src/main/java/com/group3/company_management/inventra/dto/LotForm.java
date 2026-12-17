package com.group3.company_management.inventra.dto;

import com.group3.company_management.inventra.entity.Lot;
import com.group3.company_management.inventra.entity.LotItem;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class LotForm {
    private Long id;
    private Long warehouseId;
    /** true: khai báo tồn đầu kỳ – ghi tồn ngay khi lưu. */
    private boolean opening;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate receivedDate;
    private String note;
    private List<LotItemForm> items = new ArrayList<>();

    public static LotForm from(Lot lot) {
        LotForm form = new LotForm();
        form.setId(lot.getId());
        form.setWarehouseId(lot.getWarehouse().getId());
        form.setReceivedDate(lot.getReceivedDate());
        form.setNote(lot.getNote());
        for (LotItem item : lot.getItems()) {
            LotItemForm row = new LotItemForm();
            row.setId(item.getId());
            row.setProductId(item.getProduct().getId());
            row.setDeclaredQty(item.getDeclaredQty());
            row.setMfgDate(item.getMfgDate());
            row.setExpDate(item.getExpDate());
            row.setNote(item.getNote());
            row.setLocked(item.getQtyOut().signum() > 0);
            form.getItems().add(row);
        }
        return form;
    }
}
