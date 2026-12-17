package com.hamedsobat.carrental.controller;

import com.hamedsobat.carrental.dto.response.BranchResponse;
import com.hamedsobat.carrental.service.BranchService;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/branches")
public class BranchController {
    @Autowired
    private BranchService branchService;

    @GetMapping
    public List<BranchResponse> list() {
        return branchService.list();
    }
}
