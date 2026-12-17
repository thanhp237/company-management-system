package com.group3.company_management.inventra.service;

import com.group3.company_management.core.entity.User;
import com.group3.company_management.core.repository.UserRepository;
import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.entity.Warehouse;
import com.group3.company_management.inventra.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Phạm vi dữ liệu kho: thủ kho chỉ thấy kho mình phụ trách; các vai trò xem khác thấy tất cả.
 */
@Component
@RequiredArgsConstructor
public class WarehouseScope {

    private static final Set<String> FULL_ACCESS_ROLES = Set.of(
            "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_SALES_MANAGER", "ROLE_SALES", "ROLE_DIRECTOR", "ROLE_ACCOUNTANT",
            "ROLE_PURCHASING", "ROLE_" + InventraRoles.WAREHOUSE_MANAGER);

    private final UserRepository userRepository;
    private final WarehouseRepository warehouseRepository;

    public record Scope(boolean all, Long userId, Set<Long> warehouseIds) {
        public boolean allows(Long warehouseId) {
            return all || warehouseIds.contains(warehouseId);
        }

        /** Danh sách id không rỗng để truyền vào câu truy vấn IN. */
        public List<Long> idsForQuery() {
            return warehouseIds.isEmpty() ? List.of(-1L) : List.copyOf(warehouseIds);
        }
    }

    public Scope current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Set<String> authorities = authorities(auth);
        Long userId = currentUserId(auth);
        if (authorities.stream().anyMatch(FULL_ACCESS_ROLES::contains)) {
            return new Scope(true, userId, Set.of());
        }
        if (userId == null) {
            return new Scope(false, null, Set.of());
        }
        Set<Long> ids = warehouseRepository.findActiveByKeeper(userId).stream()
                .map(Warehouse::getId)
                .collect(Collectors.toSet());
        return new Scope(false, userId, ids);
    }

    public void requireAccess(Long warehouseId) {
        if (!current().allows(warehouseId)) {
            throw new AccessDeniedException("Bạn không phụ trách kho này");
        }
    }

    public boolean hasRole(String roleCode) {
        return authorities(SecurityContextHolder.getContext().getAuthentication()).contains("ROLE_" + roleCode);
    }

    public String currentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? "system" : auth.getName();
    }

    private Set<String> authorities(Authentication auth) {
        if (auth == null) {
            return Set.of();
        }
        return auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
    }

    private Long currentUserId(Authentication auth) {
        if (auth == null) {
            return null;
        }
        if (auth.getPrincipal() instanceof User user) {
            return user.getId();
        }
        return userRepository.findByUsername(auth.getName()).map(User::getId).orElse(null);
    }
}
