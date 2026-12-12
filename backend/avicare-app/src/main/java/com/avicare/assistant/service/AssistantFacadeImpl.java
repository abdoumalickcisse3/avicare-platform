package com.avicare.assistant.service;

import com.avicare.assistant.api.AssistantFacade;
import com.avicare.assistant.audit.AssistantAuditRepository;
import com.avicare.assistant.confirm.PendingActionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link AssistantFacade} implementation. */
@Service
@RequiredArgsConstructor
@Transactional
public class AssistantFacadeImpl implements AssistantFacade {

  private final AssistantAuditRepository auditRepository;
  private final PendingActionRepository pendingActionRepository;

  @Override
  public void eraseUserHistory(Long userId) {
    auditRepository.purgeByUserId(userId);
    pendingActionRepository.purgeByUserId(userId);
  }

  @Override
  public void eraseFarmHistory(Long farmId) {
    auditRepository.purgeByFarmId(farmId);
    pendingActionRepository.purgeByFarmId(farmId);
  }
}
