package com.group3.company_management.inventra.service;

import com.group3.company_management.core.entity.User;
import com.group3.company_management.core.repository.UserRepository;
import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.dto.ImportResult;
import com.group3.company_management.inventra.dto.WarehouseForm;
import com.group3.company_management.inventra.entity.Warehouse;
import com.group3.company_management.inventra.entity.WarehouseType;
import com.group3.company_management.inventra.repository.LotRepository;
import com.group3.company_management.inventra.repository.ProductWarehouseRepository;
import com.group3.company_management.inventra.repository.WarehouseRepository;
import com.group3.company_management.inventra.repository.WarehouseTypeRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class WarehouseService {

    static final String[] IMPORT_HEADERS = {
            "Mã kho (*)", "Tên kho (*)", "Loại kho (*)", "Diện tích (m2)", "Tên đăng nhập thủ kho",
            "Tỉnh/Thành phố", "Phường/Xã", "Địa chỉ", "Ghi chú"
    };
    private static final int MAX_IMPORT_ROWS = 1000;
    private static final long MAX_IMPORT_SIZE = 5L * 1024 * 1024;

    private final WarehouseRepository warehouseRepository;
    private final WarehouseTypeRepository warehouseTypeRepository;
    private final ProductWarehouseRepository productWarehouseRepository;
    private final LotRepository lotRepository;
    private final UserRepository userRepository;
    private final WarehouseScope warehouseScope;

    // ---------------------------------------------------------------- đọc

    @Transactional(readOnly = true)
    public Page<Warehouse> search(String keyword, Long typeId, int page) {
        WarehouseScope.Scope scope = warehouseScope.current();
        Long keeperFilter = scope.all() ? null : (scope.userId() == null ? -1L : scope.userId());
        return warehouseRepository.search(blankToNull(keyword), typeId, keeperFilter,
                PageRequest.of(Math.max(page, 0), 10, Sort.by("code").ascending()));
    }

    /** Kho người dùng hiện tại được thao tác – dùng cho ô chọn kho. */
    @Transactional(readOnly = true)
    public List<Warehouse> listInScope() {
        WarehouseScope.Scope scope = warehouseScope.current();
        return scope.all() ? warehouseRepository.findActiveWithDetails()
                : warehouseRepository.findActiveByKeeper(scope.userId() == null ? -1L : scope.userId());
    }

    /** Tất cả kho đang hoạt động – dùng khi gán kho quản lý cho hàng hoá. */
    @Transactional(readOnly = true)
    public List<Warehouse> listAll() {
        return warehouseRepository.findActiveWithDetails();
    }

    @Transactional(readOnly = true)
    public Warehouse get(Long id) {
        Warehouse warehouse = warehouseRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kho"));
        warehouseScope.requireAccess(warehouse.getId());
        // nạp quan hệ lazy cho view
        if (warehouse.getType() != null) {
            warehouse.getType().getName();
        }
        if (warehouse.getKeeper() != null) {
            warehouse.getKeeper().getFullName();
        }
        return warehouse;
    }

    @Transactional(readOnly = true)
    public List<User> keeperCandidates() {
        return userRepository.findActiveUsersByRoleCode(InventraRoles.WAREHOUSE_KEEPER);
    }

    @Transactional(readOnly = true)
    public List<WarehouseType> activeTypes() {
        return warehouseTypeRepository.findByActiveTrueOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public List<WarehouseType> allTypes() {
        return warehouseTypeRepository.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> warehouseCountByType() {
        return warehouseRepository.findActiveWithDetails().stream()
                .collect(Collectors.groupingBy(w -> w.getType().getId(), Collectors.counting()));
    }

    @Transactional(readOnly = true)
    public boolean canDelete(Long warehouseId) {
        return productWarehouseRepository.sumOnHandByWarehouse(warehouseId).signum() == 0
                && lotRepository.countByWarehouseIdAndDeletedFalse(warehouseId) == 0;
    }

    // ---------------------------------------------------------------- ghi

    public Warehouse create(WarehouseForm form) {
        String code = InventraCodes.normalizeWarehouseCode(required(form.getCode(), "Vui lòng nhập mã kho"));
        validateCode(code);
        if (warehouseRepository.existsByCodeIgnoreCase(code)) {
            throw new IllegalArgumentException("Mã kho " + code + " đã tồn tại (kể cả kho đã xoá)");
        }
        Warehouse warehouse = Warehouse.builder()
                .code(code)
                .locationCode(InventraCodes.locationCode(code))
                .qrContent(InventraCodes.warehouseQr(code))
                .build();
        apply(warehouse, form);
        return warehouseRepository.save(warehouse);
    }

    public Warehouse update(WarehouseForm form) {
        Warehouse warehouse = warehouseRepository.findByIdAndDeletedFalse(required(form.getId(), "Thiếu kho"))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kho"));
        String submittedCode = InventraCodes.normalizeWarehouseCode(form.getCode());
        if (submittedCode != null && !submittedCode.isEmpty() && !submittedCode.equals(warehouse.getCode())) {
            throw new IllegalArgumentException("Mã kho không được đổi sau khi tạo vì đã in trên tem");
        }
        apply(warehouse, form);
        return warehouseRepository.save(warehouse);
    }

    public void delete(Long id) {
        Warehouse warehouse = warehouseRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kho"));
        if (!canDelete(id)) {
            throw new IllegalArgumentException("Không thể xoá kho " + warehouse.getCode() + " vì còn tồn hoặc còn lô");
        }
        productWarehouseRepository.deleteAll(productWarehouseRepository.findByWarehouseWithProduct(id));
        warehouse.setDeleted(true);
        warehouseRepository.save(warehouse);
    }

    public WarehouseType addType(String name, String description) {
        String normalized = required(name, "Vui lòng nhập tên loại kho");
        if (normalized.length() > 100) {
            throw new IllegalArgumentException("Tên loại kho tối đa 100 ký tự");
        }
        if (warehouseTypeRepository.existsByNameIgnoreCase(normalized)) {
            throw new IllegalArgumentException("Loại kho \"" + normalized + "\" đã tồn tại");
        }
        return warehouseTypeRepository.save(WarehouseType.builder()
                .name(normalized).description(blankToNull(description)).build());
    }

    public void toggleType(Long id) {
        WarehouseType type = warehouseTypeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy loại kho"));
        type.setActive(!type.isActive());
        warehouseTypeRepository.save(type);
    }

    // ---------------------------------------------------------------- import

    /** Import tất cả hoặc không dòng nào: có lỗi ở bất kỳ dòng nào thì trả về danh sách lỗi và không lưu. */
    public ImportResult importExcel(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return new ImportResult(0, List.of("Vui lòng chọn file Excel (.xlsx)"));
        }
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!filename.endsWith(".xlsx")) {
            return new ImportResult(0, List.of("Chỉ hỗ trợ file .xlsx"));
        }
        if (file.getSize() > MAX_IMPORT_SIZE) {
            return new ImportResult(0, List.of("File vượt quá 5MB"));
        }

        Map<String, WarehouseType> types = warehouseTypeRepository.findByActiveTrueOrderByNameAsc().stream()
                .collect(Collectors.toMap(t -> t.getName().toLowerCase(Locale.ROOT), Function.identity(), (a, b) -> a));
        Map<String, User> keepers = keeperCandidates().stream()
                .collect(Collectors.toMap(u -> u.getUsername().toLowerCase(Locale.ROOT), Function.identity(), (a, b) -> a));

        List<String> errors = new ArrayList<>();
        List<Warehouse> toSave = new ArrayList<>();
        Set<String> codesInFile = new HashSet<>();
        DataFormatter formatter = new DataFormatter(Locale.ROOT);

        try (InputStream in = file.getInputStream(); Workbook workbook = new XSSFWorkbook(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(0);
            if (header == null || !headerMatches(header, formatter)) {
                return new ImportResult(0, List.of("Sai mẫu file: dòng đầu phải là tiêu đề của file mẫu. Hãy tải file mẫu và nhập lại."));
            }
            int last = sheet.getLastRowNum();
            if (last > MAX_IMPORT_ROWS) {
                return new ImportResult(0, List.of("Tối đa " + MAX_IMPORT_ROWS + " dòng mỗi lần import"));
            }
            for (int r = 1; r <= last; r++) {
                Row row = sheet.getRow(r);
                if (row == null || isBlankRow(row, formatter)) {
                    continue;
                }
                int line = r + 1;
                String code = InventraCodes.normalizeWarehouseCode(text(row, 0, formatter));
                String name = text(row, 1, formatter);
                String typeName = text(row, 2, formatter);
                String areaText = text(row, 3, formatter);
                String keeperName = text(row, 4, formatter);

                List<String> rowErrors = new ArrayList<>();
                if (code == null || code.isEmpty()) {
                    rowErrors.add("thiếu mã kho");
                } else if (!InventraCodes.WAREHOUSE_CODE.matcher(code).matches()) {
                    rowErrors.add("mã kho \"" + code + "\" chỉ gồm A-Z, 0-9, - và _ (2–30 ký tự)");
                } else if (!codesInFile.add(code)) {
                    rowErrors.add("mã kho " + code + " bị trùng trong file");
                } else if (warehouseRepository.existsByCodeIgnoreCase(code)) {
                    rowErrors.add("mã kho " + code + " đã tồn tại");
                }
                if (name == null || name.isEmpty()) {
                    rowErrors.add("thiếu tên kho");
                } else if (name.length() > 150) {
                    rowErrors.add("tên kho quá 150 ký tự");
                }
                WarehouseType type = typeName == null ? null : types.get(typeName.toLowerCase(Locale.ROOT));
                if (typeName == null || typeName.isEmpty()) {
                    rowErrors.add("thiếu loại kho");
                } else if (type == null) {
                    rowErrors.add("loại kho \"" + typeName + "\" không có trong danh mục");
                }
                BigDecimal area = null;
                if (areaText != null && !areaText.isEmpty()) {
                    try {
                        area = new BigDecimal(areaText.replace(",", ""));
                        if (area.signum() < 0) {
                            rowErrors.add("diện tích không được âm");
                        }
                    } catch (NumberFormatException exception) {
                        rowErrors.add("diện tích \"" + areaText + "\" không phải số");
                    }
                }
                User keeper = null;
                if (keeperName != null && !keeperName.isEmpty()) {
                    keeper = keepers.get(keeperName.toLowerCase(Locale.ROOT));
                    if (keeper == null) {
                        rowErrors.add("không tìm thấy thủ kho có tên đăng nhập \"" + keeperName + "\"");
                    }
                }

                if (!rowErrors.isEmpty()) {
                    errors.add("Dòng " + line + ": " + String.join("; ", rowErrors));
                    continue;
                }
                toSave.add(Warehouse.builder()
                        .code(code)
                        .name(name)
                        .type(type)
                        .area(area)
                        .keeper(keeper)
                        .province(limit(text(row, 5, formatter), 100))
                        .ward(limit(text(row, 6, formatter), 100))
                        .address(limit(text(row, 7, formatter), 255))
                        .note(text(row, 8, formatter))
                        .locationCode(InventraCodes.locationCode(code))
                        .qrContent(InventraCodes.warehouseQr(code))
                        .build());
            }
        } catch (IOException | RuntimeException exception) {
            return new ImportResult(0, List.of("Không đọc được file Excel: " + exception.getMessage()));
        }

        if (!errors.isEmpty()) {
            return new ImportResult(0, errors);
        }
        if (toSave.isEmpty()) {
            return new ImportResult(0, List.of("File không có dòng dữ liệu nào"));
        }
        warehouseRepository.saveAll(toSave);
        return new ImportResult(toSave.size(), List.of());
    }

    @Transactional(readOnly = true)
    public byte[] importTemplate() {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Kho");
            CellStyle headerStyle = workbook.createCellStyle();
            Font bold = workbook.createFont();
            bold.setBold(true);
            headerStyle.setFont(bold);
            Row header = sheet.createRow(0);
            for (int i = 0; i < IMPORT_HEADERS.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(IMPORT_HEADERS[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, 22 * 256);
            }
            String sampleType = activeTypes().stream().findFirst().map(WarehouseType::getName).orElse("Kho NVL nhựa");
            Row sample = sheet.createRow(1);
            String[] values = {"KHO-HN01", "Kho Hà Nội 01", sampleType, "1200", "", "Hà Nội", "Phường Dịch Vọng", "Số 1 Xuân Thuỷ", "Xoá dòng mẫu này trước khi import"};
            for (int i = 0; i < values.length; i++) {
                sample.createCell(i).setCellValue(values[i]);
            }

            Sheet typesSheet = workbook.createSheet("Loại kho hợp lệ");
            int r = 0;
            for (WarehouseType type : activeTypes()) {
                typesSheet.createRow(r++).createCell(0).setCellValue(type.getName());
            }
            typesSheet.setColumnWidth(0, 30 * 256);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Không tạo được file mẫu", exception);
        }
    }

    // ---------------------------------------------------------------- hỗ trợ

    private void apply(Warehouse warehouse, WarehouseForm form) {
        String name = required(form.getName(), "Vui lòng nhập tên kho");
        if (name.length() > 150) {
            throw new IllegalArgumentException("Tên kho tối đa 150 ký tự");
        }
        WarehouseType type = warehouseTypeRepository.findById(required(form.getTypeId(), "Vui lòng chọn loại kho"))
                .orElseThrow(() -> new IllegalArgumentException("Loại kho không hợp lệ"));
        if (!type.isActive() && (warehouse.getType() == null || !type.getId().equals(warehouse.getType().getId()))) {
            throw new IllegalArgumentException("Loại kho đã ngừng sử dụng");
        }
        if (form.getArea() != null && form.getArea().signum() < 0) {
            throw new IllegalArgumentException("Diện tích không được âm");
        }
        User keeper = null;
        if (form.getKeeperId() != null) {
            keeper = keeperCandidates().stream()
                    .filter(user -> user.getId().equals(form.getKeeperId()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Thủ kho phải là nhân viên có vai trò Thủ kho"));
        }
        warehouse.setName(name);
        warehouse.setType(type);
        warehouse.setArea(form.getArea());
        warehouse.setKeeper(keeper);
        warehouse.setProvince(limit(blankToNull(form.getProvince()), 100));
        warehouse.setWard(limit(blankToNull(form.getWard()), 100));
        warehouse.setAddress(limit(blankToNull(form.getAddress()), 255));
        warehouse.setNote(blankToNull(form.getNote()));
    }

    private static void validateCode(String code) {
        if (!InventraCodes.WAREHOUSE_CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("Mã kho chỉ gồm chữ in hoa A-Z, số, dấu - và _ (2–30 ký tự)");
        }
    }

    private static boolean headerMatches(Row header, DataFormatter formatter) {
        for (int i = 0; i < IMPORT_HEADERS.length; i++) {
            String value = text(header, i, formatter);
            if (value == null || !value.equalsIgnoreCase(IMPORT_HEADERS[i])) {
                return false;
            }
        }
        return true;
    }

    private static boolean isBlankRow(Row row, DataFormatter formatter) {
        for (int i = 0; i < IMPORT_HEADERS.length; i++) {
            String value = text(row, i, formatter);
            if (value != null && !value.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static String text(Row row, int index, DataFormatter formatter) {
        Cell cell = row.getCell(index);
        if (cell == null || cell.getCellType() == CellType.BLANK) {
            return null;
        }
        String value = formatter.formatCellValue(cell).trim();
        return value.isEmpty() ? null : value;
    }

    private static String required(String value, String message) {
        String normalized = blankToNull(value);
        if (normalized == null) {
            throw new IllegalArgumentException(message);
        }
        return normalized;
    }

    private static <T> T required(T value, String message) {
        if (value == null) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }

    static String blankToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static String limit(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
