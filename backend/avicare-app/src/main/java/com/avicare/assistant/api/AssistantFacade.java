package com.avicare.assistant.api;

/**
 * Public surface of the assistant context for the other contexts.
 *
 * <p>Its tables reference farms and users by id, without a foreign key (ADR-008): erasing a farm or
 * anonymising an account leaves them untouched. Whoever erases must call this as well, or the
 * questions people typed — kept verbatim — outlive the account they came from.
 */
public interface AssistantFacade {

  /** Delete every assistant turn and pending claim the user authored, on any farm. */
  void eraseUserHistory(Long userId);

  /** Delete every assistant turn and pending claim of a farm, whoever authored them. */
  void eraseFarmHistory(Long farmId);
}
