package com.fitness.nosql_lab1.configs;

import com.fitness.nosql_lab1.dtos.AuthDto;
import com.fitness.nosql_lab1.objects.user.Role;
import com.fitness.nosql_lab1.services.AuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class SessionTokenFilter extends OncePerRequestFilter {

    private final AuthService authService;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            Optional<AuthDto.SessionInfo> sessionOpt = authService.validateToken(token);

            if (sessionOpt.isPresent()) {
                AuthDto.SessionInfo session = sessionOpt.get();

                Role effectiveRole = session.getRole();

                String actAsUserHeader = request.getHeader("X-Act-As-User");
                if (session.getRole() == Role.MODERATOR && "true".equalsIgnoreCase(actAsUserHeader)) {
                    effectiveRole = Role.USER;
                }

                var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + effectiveRole.name()));

                var authentication = new UsernamePasswordAuthenticationToken(
                        session.getUsername(),
                        token,
                        authorities
                );
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }

        filterChain.doFilter(request, response);
    }
}
