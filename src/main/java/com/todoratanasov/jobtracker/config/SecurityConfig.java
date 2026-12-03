package com.todoratanasov.jobtracker.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.todoratanasov.jobtracker.controller.ApiPaths;
import com.todoratanasov.jobtracker.security.ProblemAuthenticationEntryPoint;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

  private static final RequestMatcher PUBLIC_ROUTES = new OrRequestMatcher(
      Stream.of(
          ApiPaths.API_PREFIX + ApiPaths.AUTH + "/**",
          ApiPaths.API_DOCS + "/**",
          ApiPaths.API_DOCS + ".yaml",
          ApiPaths.SWAGGER_UI + "/**",
          ApiPaths.SWAGGER_UI + ".html",
          ApiPaths.ACTUATOR_HEALTH + "/**"
      ).<RequestMatcher>map(PathPatternRequestMatcher.withDefaults()::matcher).toList()
  );

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  public SecretKey jwtKey(JwtProperties properties) {
    return new SecretKeySpec(properties.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
  }

  @Bean
  public JwtEncoder jwtEncoder(SecretKey jwtKey) {
    return new NimbusJwtEncoder(new ImmutableSecret<>(jwtKey));
  }

  @Bean
  public JwtDecoder jwtDecoder(SecretKey jwtKey) {
    return NimbusJwtDecoder.withSecretKey(jwtKey).macAlgorithm(MacAlgorithm.HS256).build();
  }

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http, ProblemAuthenticationEntryPoint entryPoint)
      throws Exception {
    http
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth -> auth
                .requestMatchers(PUBLIC_ROUTES).permitAll()
                .anyRequest().authenticated()
        ).oauth2ResourceServer(
            oauth -> oauth
                .jwt(Customizer.withDefaults())
                .bearerTokenResolver(bearerTokenResolverIgnoringPublicRoutes())
                .authenticationEntryPoint(entryPoint)
        );

    return http.build();
  }

  // Spring reads the Authorization header on every request, so a stale token would fail a public route before its
  // controller runs: a client refreshing an expired token with that token still attached could never refresh
  private static BearerTokenResolver bearerTokenResolverIgnoringPublicRoutes() {
    BearerTokenResolver headerResolver = new DefaultBearerTokenResolver();
    return request -> PUBLIC_ROUTES.matches(request) ? null : headerResolver.resolve(request);
  }
}
