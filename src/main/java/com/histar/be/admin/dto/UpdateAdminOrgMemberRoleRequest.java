package com.histar.be.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateAdminOrgMemberRoleRequest(
        @NotBlank @Size(max = 32) String orgRole) {}
