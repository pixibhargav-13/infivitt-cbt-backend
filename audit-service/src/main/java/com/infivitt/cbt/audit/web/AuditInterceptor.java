package com.infivitt.cbt.audit.web;

import com.infivitt.cbt.audit.db.AuditLogEntity;
import com.infivitt.cbt.audit.service.AuditService;
import com.infivitt.cbt.common.util.Text;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import com.infivitt.cbt.usermanagement.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Records every state-changing API call after it completes: who, what, outcome, from where.
 * Exam autosaves are skipped - they fire every few seconds per student and would drown the log;
 * starting and submitting an attempt are still recorded.
 */
@Component
@RequiredArgsConstructor
public class AuditInterceptor implements HandlerInterceptor {

  private static final Set<String> MUTATING = Set.of("POST", "PUT", "PATCH", "DELETE");
  private static final String STARTED_AT = AuditInterceptor.class.getName() + ".start";

  private final AuditService auditService;
  private final Clock clock;

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    request.setAttribute(STARTED_AT, clock.millis());
    return true;
  }

  @Override
  public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
    String path = request.getRequestURI();
    if (!MUTATING.contains(request.getMethod()) || skip(path)) return;
    AuditLogEntity e = new AuditLogEntity();
    AuthenticatedUser user = CurrentUser.find().orElse(null);
    if (user != null) {
      e.setUserId(user.userId());
      e.setUserEmail(user.email());
      e.setRole(user.role().name());
    }
    e.setMethod(request.getMethod());
    e.setPath(Text.truncate(path, 1000));
    e.setStatus(response.getStatus());
    e.setIp(Text.truncate(request.getRemoteAddr(), 64));
    e.setUserAgent(Text.truncate(request.getHeader("User-Agent"), 500));
    Object start = request.getAttribute(STARTED_AT);
    if (start instanceof Long s) e.setDurationMs(clock.millis() - s);
    e.setCreatedAt(clock.instant());
    auditService.record(e);
  }

  private static boolean skip(String path) {
    return path.endsWith("/answers");
  }
}
