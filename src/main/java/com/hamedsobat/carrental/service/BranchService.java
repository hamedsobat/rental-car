package com.hamedsobat.carrental.service;

import com.hamedsobat.carrental.dto.response.BranchResponse;
import com.hamedsobat.carrental.mapper.BranchMapper;
import com.hamedsobat.carrental.repository.BranchRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BranchService {
    @Autowired
    private BranchRepository branchRepository;

    public List<BranchResponse> list() {
        return branchRepository.findAllByOrderByNameAsc().stream().map(BranchMapper::toResponse).toList();
    }
}
