import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  arrayRemove,
  arrayUnion,
  collection,
  deleteField,
  deleteDoc,
  doc,
  getDoc,
  getDocFromServer,
  getDocs,
  query,
  setDoc,
  updateDoc,
  where,
  writeBatch,
  Timestamp,
} from "firebase/firestore";

const rules = readFileSync(
  process.env.RULES_FILE ??
    fileURLToPath(new URL("../firestore.rules", import.meta.url)),
  "utf8",
);

const testEnv = await initializeTestEnvironment({
  projectId: "demo-kitchenflow",
  firestore: {
    rules,
    host: "127.0.0.1",
    port: Number(process.env.FIRESTORE_PORT ?? 8180),
  },
});

const now = () => Timestamp.fromMillis(Date.now());
const inDays = (days) =>
  Timestamp.fromMillis(Date.now() + days * 24 * 60 * 60 * 1000);

const owner = { email: "owner@example.com", email_verified: true };
const guest = { email: "guest@example.com", email_verified: true };
const stranger = { email: "stranger@example.com", email_verified: true };
const third = { email: "third@example.com", email_verified: true };

const ownerDb = testEnv.authenticatedContext("owner", owner).firestore();
const guestDb = testEnv.authenticatedContext("guest", guest).firestore();
const strangerDb = testEnv.authenticatedContext("stranger", stranger).firestore();
const thirdDb = testEnv.authenticatedContext("third", third).firestore();

const listId = "list_owner";
const recipeId = "recipe_owner";

const inviteDoc = (fromEmail, fromName, role = "editor", expiresAt = inDays(14)) => ({
  entityType: "LIST",
  entityId: listId,
  toEmailLower: guest.email,
  toUid: null,
  role,
  fromUid: "owner",
  fromEmail,
  fromName,
  status: "PENDING",
  createdAt: now(),
  updatedAt: now(),
  expiresAt,
});

const tests = [];
const test = (name, fn) => tests.push({ name, fn });

async function reset() {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, "lists", listId), {
      ownerUid: "owner",
      memberUids: ["owner"],
      roles: { owner: "owner" },
      title: "Покупки",
      status: "ACTIVE",
      periodStart: "2026-12-07",
      periodEnd: "2026-12-13",
      deleted: false,
      createdAt: now(),
      updatedAt: now(),
    });
    await setDoc(doc(db, "recipes", recipeId), {
      ownerUid: "owner",
      memberUids: ["owner"],
      roles: { owner: "owner" },
      title: "Омлет",
      servings: 2,
      dishGroup: "BREAKFAST",
      deleted: false,
      createdAt: now(),
      updatedAt: now(),
    });
  });
}

async function seedInvite(id, data) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "invites", id), data);
  });
}

const inviteFor = (email, role = "editor") => {
  const data = inviteDoc(owner.email, "Владелец", role);
  return { ...data, toEmailLower: email };
};

const recipeInviteFor = (email, role = "editor") => ({
  entityType: "RECIPE",
  entityId: recipeId,
  toEmailLower: email,
  toUid: null,
  role,
  fromUid: "owner",
  fromEmail: owner.email,
  fromName: "Владелец",
  status: "PENDING",
  createdAt: now(),
  updatedAt: now(),
  expiresAt: inDays(14),
});

// Вступление по приглашению: тот же batch, что делает клиент при «Принять».
async function joinList(db, uid, user, role = "editor", displayName = "Участник") {
  const inviteId = `LIST_${listId}_${user.email}`;
  await setDoc(doc(ownerDb, "invites", inviteId), inviteFor(user.email, role));
  const batch = writeBatch(db);
  batch.update(doc(db, "lists", listId), {
    memberUids: arrayUnion(uid),
    [`roles.${uid}`]: role,
    [`memberProfiles.${uid}`]: { email: user.email, displayName },
    updatedAt: now(),
  });
  batch.update(doc(db, "invites", inviteId), {
    status: "ACCEPTED",
    toUid: uid,
    updatedAt: now(),
  });
  await assertSucceeds(batch.commit());
}

test("владелец приглашает по email", async () => {
  await reset();
  await assertSucceeds(
    setDoc(doc(ownerDb, "invites", `LIST_${listId}_${guest.email}`), inviteDoc(owner.email, "Владелец")),
  );
});

test("приглашённый видит своё приглашение и не видит чужие", async () => {
  await reset();
  await setDoc(doc(ownerDb, "invites", `LIST_${listId}_${guest.email}`), inviteDoc(owner.email, "Владелец"));

  const own = await assertSucceeds(
    getDocs(
      query(
        collection(guestDb, "invites"),
        where("toEmailLower", "==", guest.email),
        where("status", "==", "PENDING"),
      ),
    ),
  );
  if (own.size !== 1) throw new Error(`Ожидалось 1 приглашение, получено ${own.size}`);

  await assertFails(getDocs(collection(strangerDb, "invites")));
});

test("приглашённый читает список до принятия", async () => {
  await reset();
  await setDoc(doc(ownerDb, "invites", `LIST_${listId}_${guest.email}`), inviteDoc(owner.email, "Владелец"));

  const list = await assertSucceeds(getDocFromServer(doc(guestDb, "lists", listId)));
  if (list.data().title !== "Покупки") throw new Error("Список не прочитан");
});

test("после отказа список не читается", async () => {
  await reset();
  await seedInvite(
    `LIST_${listId}_${guest.email}`,
    { ...inviteDoc(owner.email, "Владелец"), status: "DECLINED" },
  );

  await assertFails(getDocFromServer(doc(guestDb, "lists", listId)));
});

test("приглашённый вступает в список и получает роль", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await setDoc(doc(ownerDb, "invites", inviteId), inviteDoc(owner.email, "Владелец"));

  const batch = writeBatch(guestDb);
  batch.update(doc(guestDb, "lists", listId), {
    memberUids: arrayUnion("guest"),
    "roles.guest": "editor",
    "memberProfiles.guest": { email: guest.email, displayName: "Гость" },
    "memberProfiles.owner": { email: owner.email, displayName: "Владелец" },
    updatedAt: now(),
  });
  batch.update(doc(guestDb, "invites", inviteId), {
    status: "ACCEPTED",
    toUid: "guest",
    updatedAt: now(),
  });
  await assertSucceeds(batch.commit());

  const list = await assertSucceeds(getDoc(doc(guestDb, "lists", listId)));
  if (!list.data().memberUids.includes("guest")) throw new Error("Участник не добавлен");
  if (list.data().roles.guest !== "editor") throw new Error("Роль не записана");
});

test("приглашённый может отклонить своё приглашение", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await setDoc(doc(ownerDb, "invites", inviteId), inviteDoc(owner.email, "Владелец"));

  await assertSucceeds(
    updateDoc(doc(guestDb, "invites", inviteId), {
      status: "DECLINED",
      updatedAt: now(),
    }),
  );
});

test("отклонённое приглашение нельзя принять", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await seedInvite(inviteId, {
    ...inviteDoc(owner.email, "Владелец"),
    status: "DECLINED",
  });

  const batch = writeBatch(guestDb);
  batch.update(doc(guestDb, "lists", listId), {
    memberUids: arrayUnion("guest"),
    "roles.guest": "editor",
    updatedAt: now(),
  });
  batch.update(doc(guestDb, "invites", inviteId), {
    status: "ACCEPTED",
    toUid: "guest",
    updatedAt: now(),
  });
  await assertFails(batch.commit());
});

test("чужой не может отклонить чужое приглашение", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await setDoc(doc(ownerDb, "invites", inviteId), inviteDoc(owner.email, "Владелец"));

  await assertFails(
    updateDoc(doc(strangerDb, "invites", inviteId), {
      status: "DECLINED",
      updatedAt: now(),
    }),
  );
});

test("владелец читает свои отправленные приглашения", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await setDoc(doc(ownerDb, "invites", inviteId), inviteDoc(owner.email, "Владелец"));

  const sent = await assertSucceeds(
    getDocs(
      query(
        collection(ownerDb, "invites"),
        where("fromUid", "==", "owner"),
        where("status", "==", "PENDING"),
      ),
    ),
  );
  if (sent.size !== 1) throw new Error(`Ожидалось 1 отправленное, получено ${sent.size}`);
  if (sent.docs[0].data().toEmailLower !== guest.email) {
    throw new Error("Владелец видит чужое приглашение");
  }
});

test("чужой не читает отправленные приглашения", async () => {
  await reset();
  await setDoc(
    doc(ownerDb, "invites", `LIST_${listId}_${guest.email}`),
    inviteDoc(owner.email, "Владелец"),
  );

  await assertFails(
    getDocs(
      query(
        collection(strangerDb, "invites"),
        where("fromUid", "==", "owner"),
        where("status", "==", "PENDING"),
      ),
    ),
  );
});

test("после отмены приглашение исчезает у адресата", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await setDoc(doc(ownerDb, "invites", inviteId), inviteDoc(owner.email, "Владелец"));

  const before = await assertSucceeds(
    getDocs(
      query(
        collection(guestDb, "invites"),
        where("toEmailLower", "==", guest.email),
        where("status", "==", "PENDING"),
      ),
    ),
  );
  if (before.size !== 1) throw new Error(`Ожидалось 1 приглашение, получено ${before.size}`);

  await assertSucceeds(deleteDoc(doc(ownerDb, "invites", inviteId)));

  const after = await assertSucceeds(
    getDocs(
      query(
        collection(guestDb, "invites"),
        where("toEmailLower", "==", guest.email),
        where("status", "==", "PENDING"),
      ),
    ),
  );
  if (after.size !== 0) throw new Error(`После отмены осталось ${after.size}`);
});

test("чужой не может отменить отправленное приглашение", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await setDoc(doc(ownerDb, "invites", inviteId), inviteDoc(owner.email, "Владелец"));

  await assertFails(deleteDoc(doc(strangerDb, "invites", inviteId)));
});

test("без приглашения вступить нельзя", async () => {
  await reset();
  await assertFails(
    updateDoc(doc(strangerDb, "lists", listId), {
      memberUids: arrayUnion("stranger"),
      "roles.stranger": "editor",
      updatedAt: now(),
    }),
  );
});

test("приглашённый не может подменить роль на owner", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await setDoc(doc(ownerDb, "invites", inviteId), inviteDoc(owner.email, "Владелец", "viewer"));

  await assertFails(
    updateDoc(doc(guestDb, "lists", listId), {
      memberUids: arrayUnion("guest"),
      "roles.guest": "owner",
      updatedAt: now(),
    }),
  );
});

test("просроченное приглашение не работает", async () => {
  await reset();
  await seedInvite(
    `LIST_${listId}_${guest.email}`,
    inviteDoc(owner.email, "Владелец", "editor", inDays(-1)),
  );

  await assertFails(
    updateDoc(doc(guestDb, "lists", listId), {
      memberUids: arrayUnion("guest"),
      "roles.guest": "editor",
      updatedAt: now(),
    }),
  );
});

test("читатель после вступления не может писать", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await setDoc(doc(ownerDb, "invites", inviteId), inviteDoc(owner.email, "Владелец", "viewer"));

  const batch = writeBatch(guestDb);
  batch.update(doc(guestDb, "lists", listId), {
    memberUids: arrayUnion("guest"),
    "roles.guest": "viewer",
    "memberProfiles.guest": { email: guest.email, displayName: "Гость" },
    updatedAt: now(),
  });
  batch.update(doc(guestDb, "invites", inviteId), {
    status: "ACCEPTED",
    toUid: "guest",
    updatedAt: now(),
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(getDoc(doc(guestDb, "lists", listId)));
  await assertFails(
    setDoc(doc(guestDb, "lists", listId, "items", "item_1"), {
      name: "Молоко",
      deleted: false,
      updatedAt: now(),
    }),
  );
  await assertSucceeds(
    setDoc(doc(ownerDb, "lists", listId, "items", "item_1"), {
      name: "Молоко",
      deleted: false,
      updatedAt: now(),
    }),
  );
});

test("редактор не может менять состав участников", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await setDoc(doc(ownerDb, "invites", inviteId), inviteDoc(owner.email, "Владелец", "editor"));
  const batch = writeBatch(guestDb);
  batch.update(doc(guestDb, "lists", listId), {
    memberUids: arrayUnion("guest"),
    "roles.guest": "editor",
    updatedAt: now(),
  });
  batch.update(doc(guestDb, "invites", inviteId), {
    status: "ACCEPTED",
    toUid: "guest",
    updatedAt: now(),
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    updateDoc(doc(guestDb, "lists", listId), { title: "Другое название", updatedAt: now() }),
  );
  await assertFails(
    updateDoc(doc(guestDb, "lists", listId), {
      memberUids: arrayUnion("third"),
      "roles.third": "viewer",
      updatedAt: now(),
    }),
  );
});

test("нельзя подписать чужого пользователя в приглашение", async () => {
  await reset();
  await assertFails(
    setDoc(
      doc(thirdDb, "invites", `LIST_${listId}_${guest.email}`),
      inviteDoc("owner@example.com", "Самозванец"),
    ),
  );
});

test("приглашение без email отклоняется", async () => {
  await reset();
  const bad = inviteDoc(owner.email, "Владелец");
  await assertFails(
    setDoc(doc(ownerDb, "invites", `LIST_${listId}_broken`), {
      ...bad,
      toEmailLower: "broken",
    }),
  );
});

test("чужой список не читается", async () => {
  await reset();
  await assertFails(getDoc(doc(strangerDb, "lists", listId)));
});

test("владелец может переотправить приглашение", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await seedInvite(inviteId, { ...inviteDoc(owner.email, "Владелец"), status: "ACCEPTED" });

  await assertSucceeds(
    setDoc(doc(ownerDb, "invites", inviteId), inviteDoc(owner.email, "Владелец", "viewer")),
  );
});

test("чужой не может переотправить приглашение", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await seedInvite(inviteId, { ...inviteDoc(owner.email, "Владелец"), status: "ACCEPTED" });

  await assertFails(
    setDoc(doc(thirdDb, "invites", inviteId), inviteDoc("owner@example.com", "Самозванец")),
  );
});

test("переотправка не может выдать роль владельца", async () => {
  await reset();
  const inviteId = `LIST_${listId}_${guest.email}`;
  await seedInvite(inviteId, { ...inviteDoc(owner.email, "Владелец"), status: "ACCEPTED" });

  await assertFails(
    setDoc(doc(ownerDb, "invites", inviteId), inviteDoc(owner.email, "Владелец", "owner")),
  );
});

test("владелец удаляет редактора", async () => {
  await reset();
  await joinList(guestDb, "guest", guest, "editor", "Гость");

  const batch = writeBatch(ownerDb);
  batch.update(doc(ownerDb, "lists", listId), {
    memberUids: arrayRemove("guest"),
    "roles.guest": deleteField(),
    "memberProfiles.guest": deleteField(),
    updatedAt: now(),
  });
  await assertSucceeds(batch.commit());

  await assertFails(getDocFromServer(doc(guestDb, "lists", listId)));
});

test("редактор не может удалить другого участника", async () => {
  await reset();
  await joinList(guestDb, "guest", guest, "editor", "Гость");
  await joinList(thirdDb, "third", third, "viewer", "Третий");

  const batch = writeBatch(guestDb);
  batch.update(doc(guestDb, "lists", listId), {
    memberUids: arrayRemove("third"),
    "roles.third": deleteField(),
    "memberProfiles.third": deleteField(),
    updatedAt: now(),
  });
  await assertFails(batch.commit());
});

test("участник может выйти сам", async () => {
  await reset();
  await joinList(guestDb, "guest", guest, "editor", "Гость");

  const batch = writeBatch(guestDb);
  batch.update(doc(guestDb, "lists", listId), {
    memberUids: arrayRemove("guest"),
    "roles.guest": deleteField(),
    "memberProfiles.guest": deleteField(),
    updatedAt: now(),
  });
  await assertSucceeds(batch.commit());

  await assertFails(getDocFromServer(doc(guestDb, "lists", listId)));
});

test("владелец не может выйти", async () => {
  await reset();

  const batch = writeBatch(ownerDb);
  batch.update(doc(ownerDb, "lists", listId), {
    memberUids: arrayRemove("owner"),
    "roles.owner": deleteField(),
    updatedAt: now(),
  });
  await assertFails(batch.commit());
});

test("владелец приглашает в рецепт", async () => {
  await reset();
  await assertSucceeds(
    setDoc(
      doc(ownerDb, "invites", `RECIPE_${recipeId}_${guest.email}`),
      recipeInviteFor(guest.email),
    ),
  );
});

test("чужой не может пригласить в чужой рецепт", async () => {
  await reset();
  await assertFails(
    setDoc(doc(thirdDb, "invites", `RECIPE_${recipeId}_${guest.email}`), {
      ...recipeInviteFor(guest.email),
      fromUid: "third",
      fromEmail: third.email,
    }),
  );
});

test("приглашённый читает рецепт до принятия", async () => {
  await reset();
  await setDoc(
    doc(ownerDb, "invites", `RECIPE_${recipeId}_${guest.email}`),
    recipeInviteFor(guest.email),
  );

  const recipe = await assertSucceeds(getDocFromServer(doc(guestDb, "recipes", recipeId)));
  if (recipe.data().title !== "Омлет") throw new Error("Рецепт не прочитан");
});

test("чужой не читает рецепт", async () => {
  await reset();
  await assertFails(getDocFromServer(doc(strangerDb, "recipes", recipeId)));
});

test("после принятия приглашённый видит рецепт", async () => {
  await reset();
  const inviteId = `RECIPE_${recipeId}_${guest.email}`;
  await setDoc(doc(ownerDb, "invites", inviteId), recipeInviteFor(guest.email, "viewer"));

  const batch = writeBatch(guestDb);
  batch.update(doc(guestDb, "recipes", recipeId), {
    memberUids: arrayUnion("guest"),
    "roles.guest": "viewer",
    "memberProfiles.guest": { email: guest.email, displayName: "Гость" },
    "memberProfiles.owner": { email: owner.email, displayName: "Владелец" },
    updatedAt: now(),
  });
  batch.update(doc(guestDb, "invites", inviteId), {
    status: "ACCEPTED",
    toUid: "guest",
    updatedAt: now(),
  });
  await assertSucceeds(batch.commit());

  const visible = await assertSucceeds(
    getDocs(
      query(collection(guestDb, "recipes"), where("memberUids", "array-contains", "guest")),
    ),
  );
  if (visible.size !== 1) throw new Error(`Ожидался 1 рецепт, получено ${visible.size}`);
});

let failed = 0;
const filter = process.env.TEST_FILTER ?? "";
const selected = tests.filter((t) => t.name.includes(filter));
for (const { name, fn } of selected) {
  try {
    await fn();
    console.log(`ok   ${name}`);
  } catch (error) {
    failed++;
    console.log(`FAIL ${name}`);
    console.log(error);
  }
}

await testEnv.cleanup();
if (failed > 0) {
  console.log(`\n${failed} из ${selected.length} тестов упали`);
  process.exit(1);
}
console.log(`\nВсе ${selected.length} тестов прошли`);
