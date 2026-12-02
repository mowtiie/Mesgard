import { assertEquals, assertNotMatch } from "jsr:@std/assert@1";
import {
  buildContent,
  buildPushBody,
  type Delivery,
  GENERIC_BODY,
  MAX_TEXT_LENGTH,
  truncate,
  VOICE_MESSAGE_BODY,
} from "./payload.ts";

function delivery(overrides: Partial<Delivery> = {}): Delivery {
  return {
    endpoint: "https://push.example.org/endpoint-1",
    p256dh: "p256dh",
    auth_secret: "auth",
    recipient_id: "user-1",
    preview: "sender_only",
    conversation_id: "conversation-1",
    conversation_type: "direct",
    conversation_title: null,
    sender_name: "Ana Reyes",
    body: null,
    message_kind: "text",
    ...overrides,
  };
}

Deno.test("hidden mode shows only the application name", () => {
  const content = buildContent(delivery({ preview: "hidden", sender_name: null }));
  assertEquals(content, { title: "Mesgard", body: GENERIC_BODY });
});

Deno.test("sender only mode shows the sender of a direct message", () => {
  assertEquals(buildContent(delivery()), { title: "Ana Reyes", body: GENERIC_BODY });
});

Deno.test("sender only mode shows the conversation and sender of a group message", () => {
  const content = buildContent(delivery({ conversation_type: "group", conversation_title: "Grade 10 Section A" }));
  assertEquals(content, { title: "Grade 10 Section A", body: "Ana Reyes sent a message" });
});

Deno.test("sender and text mode shows the text of a direct message", () => {
  const content = buildContent(delivery({ preview: "sender_and_text", body: "See you at 8." }));
  assertEquals(content, { title: "Ana Reyes", body: "See you at 8." });
});

Deno.test("sender and text mode prefixes the sender in a group message", () => {
  const content = buildContent(
    delivery({
      preview: "sender_and_text",
      conversation_type: "announcement",
      conversation_title: "School Announcements",
      body: "Classes are suspended.",
    }),
  );
  assertEquals(content, { title: "School Announcements", body: "Ana Reyes: Classes are suspended." });
});

Deno.test("sender and text mode falls back to a generic body when the text is missing", () => {
  assertEquals(buildContent(delivery({ preview: "sender_and_text", body: null })).body, GENERIC_BODY);
});

Deno.test("long text is truncated with an ellipsis", () => {
  const text = truncate("a".repeat(MAX_TEXT_LENGTH + 50));
  assertEquals(Array.from(text).length, MAX_TEXT_LENGTH);
  assertEquals(text.endsWith("…"), true);
});

Deno.test("short text is kept and trimmed", () => {
  assertEquals(truncate("  Hello  "), "Hello");
});

Deno.test("truncation does not split a character made of two code units", () => {
  const text = truncate("\u{1F600}".repeat(MAX_TEXT_LENGTH + 5));
  assertEquals(Array.from(text).length, MAX_TEXT_LENGTH);
});

Deno.test("the push body carries only the conversation, title and body", () => {
  assertEquals(JSON.parse(buildPushBody(delivery())), {
    conversation_id: "conversation-1",
    title: "Ana Reyes",
    body: GENERIC_BODY,
    kind: "text",
  });
});

Deno.test("the push body never contains text that the preview mode does not allow", () => {
  const serialized = buildPushBody(delivery({ preview: "sender_only", body: "secret text" }));
  assertNotMatch(serialized, /secret text/);
});

Deno.test("sender only mode names a voice message in a direct conversation", () => {
  const content = buildContent(delivery({ message_kind: "voice" }));
  assertEquals(content, { title: "Ana Reyes", body: VOICE_MESSAGE_BODY });
});

Deno.test("sender only mode names a voice message in a group", () => {
  const content = buildContent(
    delivery({ message_kind: "voice", conversation_type: "group", conversation_title: "Grade 10 Section A" }),
  );
  assertEquals(content, { title: "Grade 10 Section A", body: "Ana Reyes sent a voice message" });
});

Deno.test("sender and text mode names a voice message because it has no text", () => {
  const content = buildContent(delivery({ preview: "sender_and_text", message_kind: "voice", body: "" }));
  assertEquals(content, { title: "Ana Reyes", body: VOICE_MESSAGE_BODY });
});

Deno.test("hidden mode does not reveal a voice message", () => {
  const hiddenVoice = delivery({ preview: "hidden", sender_name: null, message_kind: "voice" });
  assertEquals(buildContent(hiddenVoice), { title: "Mesgard", body: GENERIC_BODY });
  assertEquals(JSON.parse(buildPushBody(hiddenVoice)).kind, "text");
});

Deno.test("the push body carries the kind of a voice message", () => {
  assertEquals(JSON.parse(buildPushBody(delivery({ message_kind: "voice" }))).kind, "voice");
});
