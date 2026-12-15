package br.com.avalia.auth;

import br.com.feliva.auth.util.StaticPageUtil;
import jakarta.inject.Inject;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** Aplica o mesmo contexto aos HTML acessados diretamente em auth-ui. */
@WebFilter("/auth-ui/*")
public class AuthPageFilter implements Filter {
    @Inject
    private StaticPageUtil pages;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        String path = httpRequest.getRequestURI().substring(httpRequest.getContextPath().length());
        if (!path.endsWith(".html")) {
            chain.doFilter(request, response);
            return;
        }
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        if (!path.matches("/auth-ui/[a-z-]+\\.html")) {
            httpResponse.sendError(404);
            return;
        }
        if (!"GET".equals(httpRequest.getMethod()) && !"HEAD".equals(httpRequest.getMethod())) {
            httpResponse.setHeader("Allow", "GET, HEAD");
            httpResponse.sendError(405);
            return;
        }
        String html;
        try {
            html = pages.read(path.substring("/auth-ui/".length()));
        } catch (IllegalStateException exception) {
            httpResponse.sendError(404);
            return;
        }
        httpResponse.setContentType("text/html;charset=UTF-8");
        httpResponse.setHeader("Cache-Control", "no-store");
        if (!"HEAD".equals(httpRequest.getMethod())) httpResponse.getWriter().write(html);
    }
}
