package com.hamedsobat.carrental.service;

import com.hamedsobat.carrental.dto.response.AuditEventResponse;
import com.hamedsobat.carrental.entity.AuditEventEntity;
import com.hamedsobat.carrental.repository.AuditEventRepository;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class AuditService {
    @Autowired
    private AuditEventRepository auditEventRepository;
    @Autowired
    private ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String actorId, String action, String entityId, Map<String, ?> details) {
        auditEventRepository.save(new AuditEventEntity(actorId, action, entityId, objectMapper.writeValueAsString(details)));
    }

    @Transactional(readOnly = true)
    public List<AuditEventResponse> listRecent() {
        return auditEventRepository.findTop50ByOrderByCreatedAtDesc().stream().map(event ->
                new AuditEventResponse(event.getId(), event.getActorId(), event.getAction(),
                        event.getEntityId(), event.getCreatedAt())).toList();
    }
}
