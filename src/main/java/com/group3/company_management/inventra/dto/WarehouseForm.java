package com.group3.company_management.inventra.dto;

import com.group3.company_management.inventra.entity.Warehouse;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class WarehouseForm {
    private Long id;
    private String code;
    private String name;
    private Long typeId;
    private BigDecimal area;
    private Long keeperId;
    private String province;
    private String ward;
    private String address;
    private String note;

    public static WarehouseForm from(Warehouse warehouse) {
        WarehouseForm form = new WarehouseForm();
        form.setId(warehouse.getId());
        form.setCode(warehouse.getCode());
        form.setName(warehouse.getName());
        form.setTypeId(warehouse.getType() == null ? null : warehouse.getType().getId());
        form.setArea(warehouse.getArea());
        form.setKeeperId(warehouse.getKeeper() == null ? null : warehouse.getKeeper().getId());
        form.setProvince(warehouse.getProvince());
        form.setWard(warehouse.getWard());
        form.setAddress(warehouse.getAddress());
        form.setNote(warehouse.getNote());
        return form;
    }
}
