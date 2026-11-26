package com.ims.backend.modules.users.controller;

import com.ims.backend.common.ApiResponse;
import com.ims.backend.common.PageResponse;
import com.ims.backend.modules.auth.dto.UserDto;
import com.ims.backend.modules.auth.security.UserPrincipal;
import com.ims.backend.modules.users.dto.*;
import com.ims.backend.modules.users.entity.UserRole;
import com.ims.backend.modules.users.entity.UserStatus;
import com.ims.backend.modules.users.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "User Management", description = "Endpoints for managing users, roles, statuses, and administrator account approvals")
@SecurityRequirement(name = "Bearer Authentication")
public class UserController {

    private final UserService userService;

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN')")
    @Operation(summary = "Provision a new internal user (HR, Interviewer, Manager) with temporary password")
    public ResponseEntity<ApiResponse<CreatedUserResponse>> createUser(
            @Valid @RequestBody CreateUserRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("Admin {} creating new user with username: {}", principal.getUsername(), request.getUsername());
        CreatedUserResponse createdUser = userService.createUser(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        "User created successfully. Temporary credentials were sent to the user's email.",
                        createdUser
                ));
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR')")
    @Operation(summary = "List users with pagination, text search, and role/status/department filtering")
    public ResponseEntity<ApiResponse<PageResponse<UserDto>>> listUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction
    ) {
        Sort sort = "asc".equalsIgnoreCase(direction) ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);
        PageResponse<UserDto> response = userService.getUsers(search, role, departmentId, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", response));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR') or #principal.id == #id")
    @Operation(summary = "Get user profile details by ID")
    public ResponseEntity<ApiResponse<UserDto>> getUserById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UserDto userDto = userService.getUserById(id);
        return ResponseEntity.ok(ApiResponse.success("User profile retrieved successfully", userDto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN')")
    @Operation(summary = "Update user details (profile, department, designation)")
    public ResponseEntity<ApiResponse<UserDto>> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UserDto updated = userService.updateUser(id, request, principal);
        return ResponseEntity.ok(ApiResponse.success("User profile updated successfully", updated));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN')")
    @Operation(summary = "Activate, deactivate, or suspend a user account")
    public ResponseEntity<ApiResponse<UserDto>> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UserDto updated = userService.updateUserStatus(id, request.getStatus(), principal);
        return ResponseEntity.ok(ApiResponse.success("User status updated to " + request.getStatus(), updated));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN')")
    @Operation(summary = "Approve or reject a pending employee account registration")
    public ResponseEntity<ApiResponse<UserDto>> approveUser(
            @PathVariable Long id,
            @RequestParam boolean approve,
            @RequestParam(required = false) String notes,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UserDto userDto = userService.approveUserAccount(id, approve, notes, principal);
        return ResponseEntity.ok(ApiResponse.success(approve ? "Account approved" : "Account rejected", userDto));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN')")
    @Operation(summary = "Soft delete a user account")
    public ResponseEntity<ApiResponse<Void>> deleteUser(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        userService.deleteUser(id, principal);
        return ResponseEntity.ok(ApiResponse.message("User soft-deleted successfully"));
    }
}
