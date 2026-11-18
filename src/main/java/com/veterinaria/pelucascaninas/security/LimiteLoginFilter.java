package com.veterinaria.pelucascaninas.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

public class LimiteLoginFilter extends OncePerRequestFilter {
    private final LimiteIntentosLogin limite;

    public LimiteLoginFilter(LimiteIntentosLogin limite) {
        this.limite = limite;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if ("POST".equals(request.getMethod()) && "/login".equals(request.getServletPath())
                && limite.bloqueado(request.getParameter("username"), request.getRemoteAddr())) {
            response.sendRedirect(request.getContextPath() + "/login?espera");
            return;
        }
        chain.doFilter(request, response);
    }
}
