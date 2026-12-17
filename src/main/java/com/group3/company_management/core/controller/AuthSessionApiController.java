package com.group3.company_management.core.controller;

import com.group3.company_management.core.entity.User;
import com.group3.company_management.core.repository.UserRepository;
import com.group3.company_management.core.security.JwtTokenProvider;
import com.group3.company_management.inventra.config.InventraRoles;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Bổ sung cho đăng nhập JWT của giao diện React: làm mới access token và lấy thông tin người dùng hiện tại.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthSessionApiController {

    private final JwtTokenProvider tokenProvider;
    private final UserRepository userRepository;

    public record RefreshRequest(String refreshToken) {
    }

    public record MeResponse(Long id, String username, String fullName, String email, String avatarUrl,
                             String role, String roleName, boolean firstLogin, List<String> permissions) {
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@RequestBody RefreshRequest request) {
        String token = request == null ? null : request.refreshToken();
        if (token == null || !tokenProvider.validateToken(token) || !"REFRESH".equals(tokenProvider.getTokenType(token))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Phiên đăng nhập đã hết hạn"));
        }
        User user = userRepository.findByUsernameAndNotDeleted(tokenProvider.getUsernameFromToken(token)).orElse(null);
        if (user == null || !user.isEnabled() || !user.isAccountNonLocked()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Tài khoản không còn hoạt động"));
        }
        return ResponseEntity.ok(Map.of(
                "accessToken", tokenProvider.generateAccessToken(user.getId(), user.getUsername(), user.getEmail()),
                "tokenType", "Bearer"));
    }

    @GetMapping("/me")
    public ResponseEntity<MeResponse> me(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User principal)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userRepository.findById(principal.getId()).orElse(principal);
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring(5))
                .toList();
        return ResponseEntity.ok(new MeResponse(
                user.getId(), user.getUsername(), user.getFullName(), user.getEmail(), user.getAvatarUrl(),
                user.getRole() == null ? null : user.getRole().getRoleCode(),
                user.getRole() == null ? null : user.getRole().getRoleName(),
                Boolean.TRUE.equals(user.getFirstLogin()),
                InventraRoles.permissionsFor(roles)));
    }
}
