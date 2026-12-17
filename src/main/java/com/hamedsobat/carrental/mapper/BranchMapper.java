package com.hamedsobat.carrental.mapper;

import com.hamedsobat.carrental.dto.response.BranchResponse;
import com.hamedsobat.carrental.entity.BranchEntity;

public final class BranchMapper {
    private BranchMapper() { }

    public static BranchResponse toResponse(BranchEntity branch) {
        return new BranchResponse(branch.getId(), branch.getName(), branch.getCity(), branch.getAddress(), branch.getTimeZone());
    }
}
