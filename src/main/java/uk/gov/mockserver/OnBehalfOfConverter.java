package uk.gov.mockserver;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2TokenExchangeAuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationConverter;

/** Adapts the MSAL on-behalf-of request to the server's validated token exchange. */
final class OnBehalfOfConverter implements AuthenticationConverter {
  private static final String JWT_BEARER = "urn:ietf:params:oauth:grant-type:jwt-bearer";
  private static final String ACCESS_TOKEN = "urn:ietf:params:oauth:token-type:access_token";
  private final OAuth2AuthorizationService authorizations;

  OnBehalfOfConverter(OAuth2AuthorizationService authorizations) {
    this.authorizations = authorizations;
  }

  @Override
  public Authentication convert(HttpServletRequest request) {
    if (!JWT_BEARER.equals(request.getParameter("grant_type"))) return null;
    String assertion = single(request, "assertion");
    String scope = single(request, "scope");
    if (!"on_behalf_of".equals(single(request, "requested_token_use"))) {
      throw new OAuth2AuthenticationException("invalid_request");
    }
    Authentication principal = SecurityContextHolder.getContext().getAuthentication();
    if (!(principal instanceof OAuth2ClientAuthenticationToken client)
        || !client.isAuthenticated() || client.getRegisteredClient() == null) {
      throw new OAuth2AuthenticationException("invalid_client");
    }
    OAuth2Authorization authorization = authorizations.findByToken(assertion, OAuth2TokenType.ACCESS_TOKEN);
    if (authorization == null
        || !authorization.getRegisteredClientId().equals(client.getRegisteredClient().getId())
        || !AuthorizationGrantType.AUTHORIZATION_CODE.equals(authorization.getAuthorizationGrantType())) {
      throw new OAuth2AuthenticationException("invalid_grant");
    }
    Set<String> scopes = Arrays.stream(scope.split(" +")).filter(value -> !value.isBlank())
        .collect(Collectors.toSet());
    return new OAuth2TokenExchangeAuthenticationToken(ACCESS_TOKEN, assertion, ACCESS_TOKEN,
        client, null, null, Set.of(), Set.of(), scopes, Map.of());
  }

  private static String single(HttpServletRequest request, String name) {
    String[] values = request.getParameterValues(name);
    if (values == null || values.length != 1 || values[0].isBlank()) {
      throw new OAuth2AuthenticationException("invalid_request");
    }
    return values[0];
  }
}
