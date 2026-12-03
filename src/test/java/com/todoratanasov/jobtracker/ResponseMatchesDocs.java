package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.networknt.schema.Error;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.todoratanasov.jobtracker.controller.ApiPaths;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Fails any API test whose response differs from what GET /docs says the endpoint returns: an undocumented status, a
 * body the schema rejects, or a field the schema doesn't list. The front end generates its types from /docs, so this
 * keeps them true to what the server sends.
 */
final class ResponseMatchesDocs implements ResultMatcher {

  private final WebApplicationContext context;
  private final JsonMapper jsonMapper;
  private final SchemaRegistry schemas = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
  private JsonNode docs;

  private ResponseMatchesDocs(WebApplicationContext context, JsonMapper jsonMapper) {
    this.context = context;
    this.jsonMapper = jsonMapper;
  }

  @TestConfiguration
  static class Config {

    @Bean
    MockMvcBuilderCustomizer checkEveryResponseAgainstTheDocs(WebApplicationContext context, JsonMapper jsonMapper) {
      ResponseMatchesDocs matcher = new ResponseMatchesDocs(context, jsonMapper);
      return builder -> builder.alwaysExpect(matcher);
    }
  }

  @Override
  public void match(MvcResult result) throws Exception {
    MockHttpServletRequest request = result.getRequest();
    String call = request.getMethod() + " " + request.getRequestURI();
    // Paths outside the docs (the docs themselves, Swagger UI, actuator) have nothing to check against
    Optional<JsonNode> operation = findOperation(request.getRequestURI(), request.getMethod());
    if (operation.isEmpty()) {
      return;
    }

    int status = result.getResponse().getStatus();
    JsonNode documented = resolve(operation.get().path("responses").path(String.valueOf(status)));
    if (documented.isMissingNode()) {
      fail("%s returned %d, which its docs don't list", call, status);
    }

    String body = result.getResponse().getContentAsString();
    // Spring Security's own 401 has an empty body and a WWW-Authenticate challenge, even where the docs also
    // describe a problem+json 401; the docs allow it by listing that header
    String challenge = result.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE);
    if (body.isEmpty() && challenge != null && documented.path("headers").has(HttpHeaders.WWW_AUTHENTICATE)) {
      return;
    }
    Optional<JsonNode> schema = documented.path("content").valueStream().findFirst().map(media -> media.path("schema"));
    if (schema.isEmpty()) {
      assertThat(body).as("%s %d is documented without a body", call, status).isEmpty();
      return;
    }
    assertThat(schemas.getSchema(withComponents(schema.get())).validate(jsonMapper.readTree(body)))
        .extracting(Error::toString)
        .as("%s %d body %s against its documented schema", call, status, body)
        .isEmpty();
  }

  private Optional<JsonNode> findOperation(String path, String method) throws Exception {
    // Literal paths win over templated ones, so /api/auth/web/login never matches a {param} route
    return docs().path("paths").properties().stream()
        .filter(entry -> pathPattern(entry.getKey()).matcher(path).matches())
        .min(Comparator.comparingLong(entry -> entry.getKey().chars().filter(c -> c == '{').count()))
        .map(Map.Entry::getValue)
        .map(pathItem -> pathItem.path(method.toLowerCase()))
        .filter(operation -> !operation.isMissingNode());
  }

  private static Pattern pathPattern(String template) {
    return Pattern.compile(template.replaceAll("\\{[^/]+}", "[^/]+"));
  }

  private JsonNode resolve(JsonNode node) throws Exception {
    return node.has("$ref") ? docs().at(node.get("$ref").asString().substring(1)) : node;
  }

  /** The response schema with the document's components alongside, so its #/components/... references resolve. */
  private String withComponents(JsonNode schema) throws Exception {
    ObjectNode root = (ObjectNode) schema.deepCopy();
    root.set("components", docs().get("components"));
    return root.toString();
  }

  private JsonNode docs() throws Exception {
    if (docs == null) {
      String json = MockMvcBuilders.webAppContextSetup(context).build()
          .perform(get(ApiPaths.API_DOCS))
          .andReturn()
          .getResponse()
          .getContentAsString();
      ObjectNode parsed = (ObjectNode) jsonMapper.readTree(json);
      // A field the server sends but the docs leave out is drift too, so no schema accepts unlisted fields
      parsed.path("components").path("schemas").valueStream()
          .filter(schema -> schema.has("properties"))
          .forEach(schema -> ((ObjectNode) schema).put("additionalProperties", false));
      docs = parsed;
    }
    return docs;
  }
}
