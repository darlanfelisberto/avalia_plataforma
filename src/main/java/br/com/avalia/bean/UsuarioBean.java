package br.com.avalia.bean;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.faces.context.ExternalContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import br.com.feliva.sharedClass.constantes.InitConstantes;

@Named
@RequestScoped
public class UsuarioBean {
    @Inject
    private HttpServletRequest request;
    @Inject
    private ExternalContext externalContext;

    public String getNome() {
        return request.getUserPrincipal() == null ? "" : request.getUserPrincipal().getName();
    }

    public boolean isAdministrador() {
        return request.isUserInRole("admin");
    }

    public String getPerfil() {
        return isAdministrador() ? "Administrador" : "Usuário";
    }

    public void sair() throws ServletException, IOException {
        request.logout();
        externalContext.invalidateSession();
        // O Liberty conserva este cookie OIDC mesmo após request.logout().
        externalContext.addResponseCookie("WASOidcSession", "", Map.of("path", "/", "maxAge", 0, "httpOnly", true));
        String issuer = InitConstantes.OIDC_ISSUR;
        externalContext.redirect(issuer + "/logout?client_id=avalia-web&post_logout_redirect_uri="
                + URLEncoder.encode(issuer + "/account/login", StandardCharsets.UTF_8));
    }
}
