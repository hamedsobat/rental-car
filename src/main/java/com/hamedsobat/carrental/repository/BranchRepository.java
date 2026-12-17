package com.hamedsobat.carrental.repository;

import com.hamedsobat.carrental.entity.BranchEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchRepository extends JpaRepository<BranchEntity, UUID> {
    List<BranchEntity> findAllByOrderByNameAsc();
}
