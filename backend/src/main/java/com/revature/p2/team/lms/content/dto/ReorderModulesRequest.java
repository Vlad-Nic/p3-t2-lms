package com.revature.p2.team.lms.content.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public class ReorderModulesRequest {

    @NotEmpty(message = "Module ordering cannot be empty")
    private List<@NotNull(message = "Module IDs cannot be null") Long> orderedModuleIds;

    public ReorderModulesRequest() {
    }

    public List<Long> getOrderedModuleIds() {
        return orderedModuleIds;
    }

    public void setOrderedModuleIds(List<Long> orderedModuleIds) {
        this.orderedModuleIds = orderedModuleIds;
    }
}
