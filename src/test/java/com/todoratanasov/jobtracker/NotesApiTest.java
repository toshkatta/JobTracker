package com.todoratanasov.jobtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todoratanasov.jobtracker.controller.ApiPaths;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

public class NotesApiTest extends AbstractIntegrationTest {

  record NoteBody(
      UUID id,
      UUID jobApplicationId,
      String content,
      boolean important,
      Instant createdAt,
      Instant updatedAt
  ) {
  }

  private static final String NOTES_URL = ApiPaths.API_PREFIX + ApiPaths.JOB_APPLICATION_NOTES;
  private static final String NOTE_URL = NOTES_URL + "/{id}";

  private JobApplicationClient jobApplications;

  @BeforeEach
  void setUp() {
    jobApplications = new JobApplicationClient(mockMvc, jsonMapper);
  }

  private NoteBody createNote(TestUser user, UUID jobApplicationId, String content, boolean important)
      throws Exception {
    return readBody(
        mockMvc.perform(
            post(NOTES_URL, jobApplicationId)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"content": "%s", "important":%b}""".formatted(content, important))
        )
            .andExpect(status().isCreated()),
        NoteBody.class
    );
  }

  private NoteBody[] listNotes(TestUser user, UUID jobApplicationId) throws Exception {
    return readBody(
        mockMvc.perform(
            get(NOTES_URL, jobApplicationId)
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
        )
            .andExpect(status().isOk()),
        NoteBody[].class
    );
  }

  private ResultActions editNote(TestUser user, UUID jobApplicationId, UUID noteId, String noteJson) throws Exception {
    return mockMvc.perform(
        put(NOTE_URL, jobApplicationId, noteId)
            .header(HttpHeaders.AUTHORIZATION, user.authorization())
            .contentType(MediaType.APPLICATION_JSON)
            .content(noteJson)
    );
  }

  @Test
  void create_returnsTheCreatedNote_andItCanBeFetched() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody billa = jobApplications.create(user, "Billa");
    String noteBody = "Test note content";
    boolean isNoteImportant = false;

    var created = createNote(user, billa.id(), noteBody, isNoteImportant);

    assertThat(created.id()).isNotNull();
    assertThat(created.updatedAt()).isAfterOrEqualTo(created.createdAt());
    assertThat(created).isEqualTo(
        new NoteBody(created.id(), billa.id(), noteBody, isNoteImportant, created.createdAt(), created.updatedAt())
    );

    assertThat(listNotes(user, billa.id())).containsExactly(created);
  }

  @Test
  void addingEditingAndDeletingNotes_leavesTheJobApplicationsUpdatedAtUnchanged() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody penny = jobApplications.create(user, "Penny");

    NoteBody note = createNote(user, penny.id(), "Test note content", false);
    editNote(user, penny.id(), note.id(), """
        {"content": "Edited note content", "important": true}""").andExpect(status().isOk());
    mockMvc.perform(delete(NOTE_URL, penny.id(), note.id()).header(HttpHeaders.AUTHORIZATION, user.authorization()))
        .andExpect(status().isNoContent());

    assertThat(jobApplications.fetch(user, penny.id()).updatedAt()).isEqualTo(penny.updatedAt());
  }

  @Test
  void create_returnsNotesInCreationOrder() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody dayAndNight = jobApplications.create(user, "DayAndNight");
    NoteBody firstNote = createNote(user, dayAndNight.id(), "Test first note", false);
    NoteBody secondNote = createNote(user, dayAndNight.id(), "Test second note", true);
    NoteBody thirdNote = createNote(user, dayAndNight.id(), "Test third note", false);

    var notes = listNotes(user, dayAndNight.id());

    assertThat(notes).containsExactly(firstNote, secondNote, thirdNote);
    assertThat(notes).hasSize(3);
  }

  @Test
  void delete_deletesOnlyTheRequestedNote() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody olympus = jobApplications.create(user, "Olympus");
    NoteBody firstNote = createNote(user, olympus.id(), "Test first importnant note", true);
    NoteBody secondNote = createNote(user, olympus.id(), "Test second note", false);
    NoteBody thirdNote = createNote(user, olympus.id(), "Test third note", false);

    var notesBeforeDelete = listNotes(user, olympus.id());

    assertThat(notesBeforeDelete).containsExactlyInAnyOrder(firstNote, secondNote, thirdNote);
    assertThat(notesBeforeDelete).hasSize(3);

    mockMvc.perform(
        delete(NOTE_URL, olympus.id(), secondNote.id())
            .header(HttpHeaders.AUTHORIZATION, user.authorization())
    )
        .andExpect(status().isNoContent());

    var notesAfterDelete = listNotes(user, olympus.id());

    assertThat(notesAfterDelete).containsExactlyInAnyOrder(firstNote, thirdNote);
    assertThat(notesAfterDelete).hasSize(2);
  }

  @Test
  void create_withEmptyBody_returns400_listingOnlyContent() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody solevita = jobApplications.create(user, "Solevita");

    ErrorBody error = readBody(
        mockMvc.perform(
            post(NOTES_URL, solevita.id())
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
        )
            .andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error.errors())
        .extracting(FieldErrorBody::field)
        .containsExactly("content");
  }

  @Test
  void create_withBlankContent_returns400_listingRequiredContentField() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody rodnaStryaha = jobApplications.create(user, "Rodna Stryaha");

    ErrorBody error = readBody(
        mockMvc.perform(
            post(NOTES_URL, rodnaStryaha.id())
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"content": "", "important": false}""")
        )
            .andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error.errors())
        .extracting(FieldErrorBody::field)
        .containsExactly("content");
  }

  @Test
  void create_withoutImportant_defaultsToFalse() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody bozhetsi = jobApplications.create(user, "Bozhetsi");

    var note = readBody(
        mockMvc.perform(
            post(NOTES_URL, bozhetsi.id())
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"content": "Test note"}""")
        )
            .andExpect(status().isCreated()),
        NoteBody.class
    );

    assertThat(note.important()).isFalse();
  }

  @Test
  void list_fromAnotherUser_returns404() throws Exception {
    TestUser owner = registerAndLogin();
    TestUser intruder = registerAndLogin();
    JobApplicationBody toyota = jobApplications.create(owner, "Toyota");
    String intruderAuth = intruder.authorization();

    mockMvc.perform(get(NOTES_URL, toyota.id()).header(HttpHeaders.AUTHORIZATION, intruderAuth))
        .andExpect(status().isNotFound());
  }

  @Test
  void create_fromAnotherUser_returns404() throws Exception {
    TestUser owner = registerAndLogin();
    TestUser intruder = registerAndLogin();
    JobApplicationBody honda = jobApplications.create(owner, "Honda");
    String intruderAuth = intruder.authorization();

    mockMvc.perform(
        post(NOTES_URL, honda.id())
            .header(HttpHeaders.AUTHORIZATION, intruderAuth)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"content": "Test", "important": false}""")
    )
        .andExpect(status().isNotFound());
  }

  @Test
  void create_withContentAtMaxLength_succeeds_andIsStoredInFull() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody kawasaki = jobApplications.create(user, "Kawasaki");
    String maxLengthContent = "a".repeat(2000);

    NoteBody created = createNote(user, kawasaki.id(), maxLengthContent, false);

    assertThat(created.content()).hasSize(2000);

    var notes = readBody(
        mockMvc.perform(
            get(NOTES_URL, kawasaki.id())
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
        )
            .andExpect(status().isOk()),
        NoteBody[].class
    );

    assertThat(notes).containsExactly(created);
  }

  @Test
  void create_countsContentInCodePoints_upTo2000() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody kawasaki = jobApplications.create(user, "Kawasaki");
    String maxEmoji = "🚀".repeat(2000);

    NoteBody created = createNote(user, kawasaki.id(), maxEmoji, false);
    ErrorBody error = readBody(
        mockMvc.perform(
            post(NOTES_URL, kawasaki.id())
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"content": "%s", "important": false}""".formatted(maxEmoji + "🚀"))
        )
            .andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(created.content()).isEqualTo(maxEmoji);
    assertThat(error.errors()).containsExactly(new FieldErrorBody("content", "length must be at most 2000 characters"));
  }

  @Test
  void create_withContentOverMaxLength_returns400_andStoresNothing() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody kawasaki = jobApplications.create(user, "Kawasaki");
    String tooLongContent = "a".repeat(2001);

    ErrorBody error = readBody(
        mockMvc.perform(
            post(NOTES_URL, kawasaki.id())
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"content": "%s", "important": false}""".formatted(tooLongContent))
        )
            .andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error.errors())
        .extracting(FieldErrorBody::field)
        .containsExactly("content");

    var notes = readBody(
        mockMvc.perform(
            get(NOTES_URL, kawasaki.id())
                .header(HttpHeaders.AUTHORIZATION, user.authorization())
        )
            .andExpect(status().isOk()),
        NoteBody[].class
    );

    assertThat(notes).isEmpty();
  }

  @Test
  void delete_fromAnotherUser_returns404() throws Exception {
    TestUser owner = registerAndLogin();
    TestUser intruder = registerAndLogin();
    JobApplicationBody mazda = jobApplications.create(owner, "Mazda");
    NoteBody importantNote = createNote(owner, mazda.id(), "Test importnant note", true);
    NoteBody unimportantNote = createNote(owner, mazda.id(), "Test unimportnant note", false);
    String intruderAuth = intruder.authorization();

    mockMvc.perform(
        delete(NOTE_URL, mazda.id(), importantNote.id()).header(HttpHeaders.AUTHORIZATION, intruderAuth)
    )
        .andExpect(status().isNotFound());

    mockMvc.perform(
        delete(NOTE_URL, mazda.id(), unimportantNote.id()).header(HttpHeaders.AUTHORIZATION, intruderAuth)
    )
        .andExpect(status().isNotFound());

    assertThat(listNotes(owner, mazda.id())).containsExactly(importantNote, unimportantNote);
  }

  @Test
  void delete_fromAnotherJobApplication_returns404() throws Exception {
    TestUser owner = registerAndLogin();
    JobApplicationBody suzuki = jobApplications.create(owner, "Suzuki");
    JobApplicationBody yamaha = jobApplications.create(owner, "Yamaha");
    NoteBody suzukiNote = createNote(owner, suzuki.id(), "hayabusa goes fast", true);
    NoteBody yamahaNote = createNote(owner, yamaha.id(), "r1 sells", false);

    mockMvc.perform(
        delete(NOTE_URL, suzuki.id(), yamahaNote.id()).header(HttpHeaders.AUTHORIZATION, owner.authorization())
    )
        .andExpect(status().isNotFound());

    mockMvc.perform(
        delete(NOTE_URL, yamaha.id(), suzukiNote.id()).header(HttpHeaders.AUTHORIZATION, owner.authorization())
    )
        .andExpect(status().isNotFound());

    assertThat(listNotes(owner, suzuki.id())).containsExactly(suzukiNote);
    assertThat(listNotes(owner, yamaha.id())).containsExactly(yamahaNote);
  }

  @Test
  void edit_returnsTheEditedNote_movesUpdatedAtForward_andKeepsItsIdCreationTimeAndPosition() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody lidl = jobApplications.create(user, "Lidl");
    NoteBody firstNote = createNote(user, lidl.id(), "Test first note", false);
    NoteBody secondNote = createNote(user, lidl.id(), "Tset second note", false);
    NoteBody thirdNote = createNote(user, lidl.id(), "Test third note", false);

    NoteBody edited = readBody(
        editNote(user, lidl.id(), secondNote.id(), """
            {"content": "Test second note", "important": true}""")
            .andExpect(status().isOk()),
        NoteBody.class
    );

    assertThat(edited.updatedAt()).isAfter(secondNote.updatedAt());
    assertThat(edited).isEqualTo(
        new NoteBody(secondNote.id(), lidl.id(), "Test second note", true, secondNote.createdAt(), edited.updatedAt())
    );
    assertThat(listNotes(user, lidl.id())).containsExactly(firstNote, edited, thirdNote);
  }

  @Test
  void edit_withoutImportant_clearsTheFlag() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody kaufland = jobApplications.create(user, "Kaufland");
    NoteBody note = createNote(user, kaufland.id(), "Test important note", true);

    NoteBody edited = readBody(
        editNote(user, kaufland.id(), note.id(), """
            {"content": "Test no longer important note"}""")
            .andExpect(status().isOk()),
        NoteBody.class
    );

    assertThat(edited.important()).isFalse();
  }

  @Test
  void edit_withBlankContent_returns400_andLeavesTheNoteUnchanged() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody fantastico = jobApplications.create(user, "Fantastico");
    NoteBody note = createNote(user, fantastico.id(), "Test note", true);

    ErrorBody error = readBody(
        editNote(user, fantastico.id(), note.id(), """
            {"content": "", "important": false}""")
            .andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error.errors())
        .extracting(FieldErrorBody::field)
        .containsExactly("content");
    assertThat(listNotes(user, fantastico.id())).containsExactly(note);
  }

  @Test
  void edit_withContentOverMaxLength_returns400_andLeavesTheNoteUnchanged() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody tMarket = jobApplications.create(user, "T Market");
    NoteBody note = createNote(user, tMarket.id(), "Test note", true);
    String tooLongContent = "a".repeat(2001);

    ErrorBody error = readBody(
        editNote(user, tMarket.id(), note.id(), """
            {"content": "%s", "important": false}""".formatted(tooLongContent))
            .andExpect(status().isBadRequest()),
        ErrorBody.class
    );

    assertThat(error.errors())
        .extracting(FieldErrorBody::field)
        .containsExactly("content");
    assertThat(listNotes(user, tMarket.id())).containsExactly(note);
  }

  @Test
  void edit_fromAnotherUser_returns404_andLeavesTheNoteUnchanged() throws Exception {
    TestUser owner = registerAndLogin();
    TestUser intruder = registerAndLogin();
    JobApplicationBody nissan = jobApplications.create(owner, "Nissan");
    NoteBody note = createNote(owner, nissan.id(), "Test note", true);

    editNote(intruder, nissan.id(), note.id(), """
        {"content": "Test intruder note", "important": false}""")
        .andExpect(status().isNotFound());

    assertThat(listNotes(owner, nissan.id())).containsExactly(note);
  }

  @Test
  void edit_fromAnotherJobApplication_returns404() throws Exception {
    TestUser owner = registerAndLogin();
    JobApplicationBody ducati = jobApplications.create(owner, "Ducati");
    JobApplicationBody aprilia = jobApplications.create(owner, "Aprilia");
    NoteBody apriliaNote = createNote(owner, aprilia.id(), "rsv4 sounds great", false);

    editNote(owner, ducati.id(), apriliaNote.id(), """
        {"content": "panigale sounds great", "important": false}""")
        .andExpect(status().isNotFound());

    assertThat(listNotes(owner, aprilia.id())).containsExactly(apriliaNote);
  }

  @Test
  void edit_withUnknownNoteId_returns404() throws Exception {
    TestUser user = registerAndLogin();
    JobApplicationBody ktm = jobApplications.create(user, "KTM");

    editNote(user, ktm.id(), UUID.randomUUID(), """
        {"content": "Test note", "important": false}""")
        .andExpect(status().isNotFound());
  }
}
