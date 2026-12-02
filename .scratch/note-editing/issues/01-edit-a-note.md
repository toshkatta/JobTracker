# 01: Edit a Note

**What to build:** A **User** can fix or update a **Note** in place, instead of deleting it and adding it again. `PUT /api/job-applications/{jobApplicationId}/notes/{noteId}` replaces the **Note**'s content and important flag and returns the updated **Note**. It keeps its id, its creation time and its position in the list, which is ordered oldest first.

The request is the same as for adding a **Note**, with the same validation: content is required, not blank, and at most 2000 characters. `important` is optional, and leaving it out means false. Because `PUT` replaces, editing content without sending `important` clears the flag; clients send the current value to keep it.

Ownership works as on delete. A **Job Application** that doesn't exist or belongs to another **User** gets the job-application 404. A **Note** that doesn't exist or belongs to a different **Job Application** gets the note 404.

If the status-and-dates work has already given **Notes** an `updatedAt`, a successful edit moves it forward and a test asserts that. If not, the status-and-dates work adds that assertion when it lands.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] Editing a **Note** returns 200 with the new content and flag.
- [ ] A follow-up list shows the edited **Note** with the same id and `createdAt`, in its original position.
- [ ] Editing a **Note** that was important without sending `important` returns `important: false`.
- [ ] Blank content returns 400 with a `content` field error, and the **Note** is unchanged.
- [ ] Content over 2000 characters returns 400 with a `content` field error, and the **Note** is unchanged.
- [ ] Another **User** editing my **Note** gets 404, and the **Note** is unchanged.
- [ ] My **Note**'s id under my other **Job Application** gets 404.
- [ ] An unknown **Note** id gets 404.
- [ ] The endpoint appears in Swagger UI under the notes tag ("Edit a note"), with its 200, 400 and 404 responses.
- [ ] The README API overview lists the endpoint.
