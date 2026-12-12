package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.todoratanasov.jobtracker.controller.ApiPaths;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.core.util.Separators;
import tools.jackson.databind.node.ObjectNode;

/**
 * The OpenAPI document is committed as {@code docs/openapi.json}, so every change to what clients are told shows in a
 * pull request's diff. Rerunning with {@code -Ddocs.snapshot.update=true} rewrites the file from {@code /docs}.
 */
class OpenApiSnapshotTest extends AbstractIntegrationTest {

  private static final Path SNAPSHOT = Path.of("docs", "openapi.json");
  private static final String UPDATE = "docs.snapshot.update";

  // Two-space indent and every array element on its own line, so a change is a line diff of only what changed
  private static final DefaultIndenter INDENTER = new DefaultIndenter("  ", "\n");
  private static final DefaultPrettyPrinter PRINTER = new DefaultPrettyPrinter(
      Separators.createDefaultInstance().withObjectNameValueSpacing(Separators.Spacing.AFTER)
  ).withObjectIndenter(INDENTER).withArrayIndenter(INDENTER);

  @Test
  void openApiDocs_matchTheCommittedSnapshot() throws Exception {
    String served = mockMvc.perform(get(ApiPaths.API_DOCS)).andReturn().getResponse().getContentAsString();
    ObjectNode docs = (ObjectNode) jsonMapper.readTree(served);
    // servers names whoever generated the document (http://localhost in tests), not the API
    docs.remove("servers");
    // Kept in the order served: OpenApiConfig orders the paths, and two runs write identical files, so nothing is sorted
    String expected = jsonMapper.writer().with(PRINTER).writeValueAsString(docs) + "\n";

    if (Boolean.getBoolean(UPDATE)) {
      Files.writeString(SNAPSHOT, expected);
      return;
    }
    String committed = Files.exists(SNAPSHOT) ? Files.readString(SNAPSHOT) : "";
    if (!expected.equals(committed)) {
      fail(firstDifference(committed, expected));
    }
  }

  /** Names the first line that differs rather than printing both documents, and the command that rewrites the file. */
  private static String firstDifference(String committed, String served) {
    List<String> committedLines = committed.lines().toList();
    List<String> servedLines = served.lines().toList();
    int common = Math.min(committedLines.size(), servedLines.size());
    int line = 0;
    while (line < common && committedLines.get(line).equals(servedLines.get(line))) {
      line++;
    }
    return """
        %s differs from %s at line %d:
          committed: %s
          served:    %s
        If the change is meant, rerun with -D%s=true to rewrite the file, and commit it with the change.\
        """.formatted(
        SNAPSHOT,
        ApiPaths.API_DOCS,
        line + 1,
        line < committedLines.size() ? committedLines.get(line) : "(end of file)",
        line < servedLines.size() ? servedLines.get(line) : "(end of document)",
        UPDATE
    );
  }
}
