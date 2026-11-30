package com.infivitt.cbt.usermanagement.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Validates the bearer token and puts an {@link AuthenticatedUser} with its ROLE_ authority in place. */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

  private static final String BEARER = "Bearer ";

  private final JwtTokenProvider tokens;
  private final AccountStatusCache accountStatus;

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String header = request.getHeader("Authorization");
    if (header != null && header.startsWith(BEARER)) {
      try {
        JwtTokenProvider.ParsedToken parsed = tokens.parseAccessToken(header.substring(BEARER.length()));
        AuthenticatedUser user = parsed.user();
        if (accountStatus.accepts(user.userId(), parsed.tokenVersion())) {
          var auth =
              new UsernamePasswordAuthenticationToken(
                  user, null, List.of(new SimpleGrantedAuthority(user.role().authority())));
          SecurityContextHolder.getContext().setAuthentication(auth);
        } else {
          // Disabled account, or the password changed since this token was issued.
          SecurityContextHolder.clearContext();
        }
      } catch (JwtException | IllegalArgumentException ex) {
        log.debug("Rejecting access token: {}", ex.getMessage());
        SecurityContextHolder.clearContext();
      }
    }
    chain.doFilter(request, response);
  }
}
