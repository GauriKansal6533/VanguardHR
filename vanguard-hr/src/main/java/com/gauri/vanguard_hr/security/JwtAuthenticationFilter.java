package com.gauri.vanguard_hr.security;

import com.gauri.vanguard_hr.service.BlindModeService;
import com.gauri.vanguard_hr.tenant.TenantContext;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private BlindModeService blindModeService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                Claims claims = jwtUtil.parseClaims(authHeader.substring(7));
                if (claims != null) {
                    Long organizationId = jwtUtil.organizationIdOf(claims);
                    if (organizationId != null) {
                        TenantContext.set(organizationId);
                        BlindModeContext.set(blindModeService.isBlind(claims.getSubject()));
                        var authentication = new UsernamePasswordAuthenticationToken(
                                claims.getSubject(), null, List.of());
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            // Always clear, so a pooled thread never carries one user's settings into the next request.
            TenantContext.clear();
            BlindModeContext.clear();
        }
    }
}