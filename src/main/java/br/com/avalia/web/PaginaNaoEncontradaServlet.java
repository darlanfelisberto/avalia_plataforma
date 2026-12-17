package br.com.avalia.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.omnifaces.util.Servlets;

public class PaginaNaoEncontradaServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response) {
        String originalUri = (String) request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        String accept = request.getHeader("Accept");
        boolean facesResource = originalUri != null && originalUri.contains("/jakarta.faces.resource/");
        boolean pageRequest = Servlets.isFacesAjaxRequest(request)
                || originalUri != null && originalUri.endsWith(".xhtml")
                || accept != null && accept.contains("text/html");
        if (facesResource || !pageRequest) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        response.resetBuffer();
        response.setStatus(HttpServletResponse.SC_OK);
        Servlets.setNoCacheHeaders(request, response);
        Servlets.facesRedirect(request, response, request.getContextPath() + "/index.xhtml");
    }
}
