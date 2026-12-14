package com.revature.p3.lms.contentservice.api.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public class ReorderModulesRequest {

    @NotEmpty(message = "Module ordering cannot be empty")
    private List<UUID> orderedModuleIds;

    public ReorderModulesRequest() {
    }

    public List<UUID> getOrderedModuleIds() {
        return orderedModuleIds;
    }

    public void setOrderedModuleIds(@NotEmpty(message = "Module ordering cannot be empty") List<UUID> orderedModuleIds) {
        this.orderedModuleIds = orderedModuleIds;
    }
}
