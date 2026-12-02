package com.veterinaria.pelucascaninas.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;

/**
 * Registra Google como proveedor OpenID Connect solo cuando existen las credenciales.
 * Sin GOOGLE_CLIENT_ID y GOOGLE_CLIENT_SECRET la aplicación funciona igual que antes.
 */
@Configuration
@ConditionalOnExpression("!'${app.google.client-id:}'.isBlank() && !'${app.google.client-secret:}'.isBlank()")
public class GoogleOAuthConfig {
    @Bean
    public ClientRegistrationRepository clientesOAuth(@Value("${app.google.client-id}") String clientId,
            @Value("${app.google.client-secret}") String clientSecret) {
        var google = CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(clientId).clientSecret(clientSecret).build();
        return new InMemoryClientRegistrationRepository(google);
    }
}
