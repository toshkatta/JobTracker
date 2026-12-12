package com.todoratanasov.jobtracker.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.todoratanasov.jobtracker.controller.ApiPaths;
import com.todoratanasov.jobtracker.security.NfcPasswordEncoder;
import com.todoratanasov.jobtracker.security.ProblemAuthenticationEntryPoint;
import jakarta.servlet.DispatcherType;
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
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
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
      )
          .<RequestMatcher>map(PathPatternRequestMatcher.withDefaults()::matcher)
          .toList()
  );

  // Argon2id at the OWASP Password Storage Cheat Sheet's minimum. Unlike BCrypt it has no 72-byte input limit.
  private static final int ARGON2_SALT_BYTES = 16;
  private static final int ARGON2_HASH_BYTES = 32;
  private static final int ARGON2_PARALLELISM = 1;
  private static final int ARGON2_MEMORY_KIB = 19 * 1024;
  private static final int ARGON2_ITERATIONS = 2;

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new NfcPasswordEncoder(
        new Argon2PasswordEncoder(
            ARGON2_SALT_BYTES, ARGON2_HASH_BYTES, ARGON2_PARALLELISM, ARGON2_MEMORY_KIB, ARGON2_ITERATIONS
        )
    );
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
                .requestMatchers(PUBLIC_ROUTES)
                .permitAll()
                // The container forwards an exception that escaped MVC to /error without the original
                // authentication, so the error page would otherwise be answered with a 401 instead of the failure
                .dispatcherTypeMatchers(DispatcherType.ERROR)
                .permitAll()
                .anyRequest()
                .authenticated()
        )
        .oauth2ResourceServer(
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
