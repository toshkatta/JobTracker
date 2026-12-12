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
 * body the schema rejects, or a field the schema doesn't list. Clients generate their types from /docs, so this keeps
 * them true to what the server sends.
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

    // Also a bean of its own, so a test against a real server can check the responses MockMvc never sees
    @Bean
    ResponseMatchesDocs responseMatchesDocs(WebApplicationContext context, JsonMapper jsonMapper) {
      return new ResponseMatchesDocs(context, jsonMapper);
    }

    @Bean
    MockMvcBuilderCustomizer checkEveryResponseAgainstTheDocs(ResponseMatchesDocs matcher) {
      // -Ddocs.check=false lets a throwaway probe test see behaviour the docs don't describe yet
      if (!Boolean.parseBoolean(System.getProperty("docs.check", "true"))) {
        return builder -> {
        };
      }
      return builder -> builder.alwaysExpect(matcher);
    }
  }

  @Override
  public void match(MvcResult result) throws Exception {
    MockHttpServletRequest request = result.getRequest();
    // Paths outside the docs (the docs themselves, Swagger UI, actuator) have nothing to check against
    Optional<JsonNode> operation = findOperation(request.getRequestURI(), request.getMethod());
    if (operation.isPresent()) {
      check(
          request.getMethod() + " " + request.getRequestURI(),
          operation.get(),
          result.getResponse().getStatus(),
          result.getResponse().getContentAsString()
      );
    }
  }

  /**
   * Checks a response MockMvc didn't make, such as a real server's forward to /error. {@code documentedPath} is the
   * documented route the request was for: a malformed URL ({@code /api/users/me;x=1}) matches none by itself.
   */
  void checkRealServerResponse(String method, String documentedPath, int status, String body) throws Exception {
    Optional<JsonNode> operation = findOperation(documentedPath, method);
    if (operation.isEmpty()) {
      fail("%s %s is not in the docs", method, documentedPath);
    }
    check(method + " " + documentedPath, operation.get(), status, body);
  }

  private void check(String call, JsonNode operation, int status, String body) throws Exception {
    JsonNode documented = resolve(operation.path("responses").path(String.valueOf(status)));
    if (documented.isMissingNode()) {
      fail("%s returned %d, which its docs don't list", call, status);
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
    return docs().path("paths")
        .properties()
        .stream()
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
      String json = MockMvcBuilders.webAppContextSetup(context)
          .build()
          .perform(get(ApiPaths.API_DOCS))
          .andReturn()
          .getResponse()
          .getContentAsString();
      ObjectNode parsed = (ObjectNode) jsonMapper.readTree(json);
      // A field the server sends but the docs leave out is drift too, so no schema accepts unlisted fields
      parsed.path("components")
          .path("schemas")
          .valueStream()
          .filter(schema -> schema.has("properties"))
          .forEach(schema -> ((ObjectNode) schema).put("additionalProperties", false));
      docs = parsed;
    }
    return docs;
  }
}
