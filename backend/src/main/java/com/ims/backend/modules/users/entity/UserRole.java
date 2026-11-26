package com.ims.backend.modules.users.entity;

public enum UserRole {
    ADMIN,
    HR,
    INTERVIEWER,
    MANAGER,
    CANDIDATE;

    public String toAuthority() {
        return "ROLE_" + this.name();
    }
}
