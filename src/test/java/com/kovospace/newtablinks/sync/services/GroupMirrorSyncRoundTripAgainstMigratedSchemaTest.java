package com.kovospace.newtablinks.sync.services;

import static org.assertj.core.api.Assertions.assertThat;

import com.kovospace.newtablinks.common.MigratedPostgresDatabase;
import com.kovospace.newtablinks.sync.dtos.SyncPushRequestDto;
import com.kovospace.newtablinks.sync.dtos.SyncPushResultDto;
import com.kovospace.newtablinks.user.models.UserAccountStatus;
import com.kovospace.newtablinks.user.models.UserEntity;
import com.kovospace.newtablinks.user.repositories.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Groups shown on every workspace (extension #229) through a whole synchronisation.
 *
 * <p>The push is read from JSON and the snapshot written back to JSON with the application's own
 * mapper, against the schema the migration image builds (V21, {@code link_group.mirror_id}).
 * The two copies of a mirrored group are ordinary groups in two workspaces that share a
 * {@code mirrorId}; the account only has to hold it and hand it back. An upsert replaces it
 * wholesale like every other field: leaving it out makes the group an ordinary one.</p>
 */
@SpringBootTest
class GroupMirrorSyncRoundTripAgainstMigratedSchemaTest {

    private static MigratedPostgresDatabase database;

    @Autowired
    private SyncPushService syncPushService;

    @Autowired
    private SyncSnapshotService syncSnapshotService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JsonMapper jsonMapper;

    /**
     * Starts PostgreSQL and runs the migration image against it, before the application starts.
     */
    @BeforeAll
    static void startDatabaseBuiltByTheMigrationImage() {
        database = MigratedPostgresDatabase.startOrSkip();
    }

    /**
     * Stops the containers.
     */
    @AfterAll
    static void stopDatabase() {
        MigratedPostgresDatabase.stop(database);
    }

    /**
     * Points the application at the migrated database.
     *
     * @param registry the property registry
     */
    @DynamicPropertySource
    static void useTheMigratedDatabase(final DynamicPropertyRegistry registry) {
        database.registerDataSource(registry);
    }

    @Test
    @DisplayName("two copies pushed with one mirror id come back with it; a group that does not "
            + "say is not mirrored")
    void shouldCarryTheMirrorIdFromThePushIntoTheSnapshot() {
        final Account account = newAccount();
        final UUID mirrorId = UUID.randomUUID();

        pushJson(account, account.hierarchyJson(mirrorMember(mirrorId), mirrorMember(mirrorId)));

        final JsonNode snapshot = snapshotJson(account);
        assertThat(groupOf(snapshot, account.firstCopyId()).get("mirrorId").asString())
                .isEqualTo(mirrorId.toString());
        assertThat(groupOf(snapshot, account.secondCopyId()).get("mirrorId").asString())
                .isEqualTo(mirrorId.toString());
        assertThat(groupOf(snapshot, account.plainGroupId()).get("mirrorId").isNull()).isTrue();
    }

    @Test
    @DisplayName("an upsert carrying a null mirror id makes the copy an ordinary group again")
    void shouldClearTheMirrorIdWhenAnUpsertCarriesNull() {
        final Account account = newAccount();
        final UUID mirrorId = UUID.randomUUID();
        pushJson(account, account.hierarchyJson(mirrorMember(mirrorId), mirrorMember(mirrorId)));

        pushJson(account, account.hierarchyJson("\"mirrorId\": null,", "\"mirrorId\": null,"));

        final JsonNode snapshot = snapshotJson(account);
        assertThat(groupOf(snapshot, account.firstCopyId()).get("mirrorId").isNull()).isTrue();
        assertThat(groupOf(snapshot, account.secondCopyId()).get("mirrorId").isNull()).isTrue();
    }

    // ------------------------------------------------------------------ fixtures

    /**
     * The JSON member naming a mirror id, with its trailing comma.
     *
     * @param mirrorId the mirror id
     * @return the member
     */
    private static String mirrorMember(final UUID mirrorId) {
        return "\"mirrorId\": \"" + mirrorId + "\",";
    }

    /**
     * An account and the identifiers of the records pushed into it.
     *
     * @param ownerId         identifier of the account
     * @param profileId       its profile
     * @param firstWorkspace  the first workspace in that profile
     * @param secondWorkspace the second workspace in that profile
     * @param firstCopyId     the mirrored group's copy in the first workspace
     * @param secondCopyId    its copy in the second workspace
     * @param plainGroupId    an ordinary group beside the first copy
     */
    private record Account(
            UUID ownerId,
            UUID profileId,
            UUID firstWorkspace,
            UUID secondWorkspace,
            UUID firstCopyId,
            UUID secondCopyId,
            UUID plainGroupId) {

        /**
         * Writes a push of the account's whole hierarchy, as the extension sends it.
         *
         * @param firstCopyMember  JSON member, with its trailing comma, to put on the first copy
         * @param secondCopyMember the same for the second copy
         * @return the push request body
         */
        String hierarchyJson(final String firstCopyMember, final String secondCopyMember) {
            return """
                    {"originDeviceId": "a-device", "operations": [
                      {"op": "upsert", "type": "profile", "id": "%s", "name": "Profile",
                       "position": 0},
                      {"op": "upsert", "type": "environment", "id": "%s", "profileId": "%s",
                       "name": "Work", "position": 0},
                      {"op": "upsert", "type": "environment", "id": "%s", "profileId": "%s",
                       "name": "Home", "position": 1},
                      {"op": "upsert", "type": "group", "id": "%s", "environmentId": "%s", %s
                       "name": "Tools", "position": 0},
                      {"op": "upsert", "type": "group", "id": "%s", "environmentId": "%s", %s
                       "name": "Tools", "position": 3},
                      {"op": "upsert", "type": "group", "id": "%s", "environmentId": "%s",
                       "name": "Plain", "position": 1}
                    ]}
                    """.formatted(
                    profileId,
                    firstWorkspace, profileId,
                    secondWorkspace, profileId,
                    firstCopyId, firstWorkspace, firstCopyMember,
                    secondCopyId, secondWorkspace, secondCopyMember,
                    plainGroupId, firstWorkspace);
        }
    }

    /**
     * Creates an account with nothing in it yet, and chooses the identifiers it will be given.
     *
     * @return the account
     */
    private Account newAccount() {
        final String unique = UUID.randomUUID().toString().substring(0, 8);
        final UserEntity owner = userRepository.save(new UserEntity("mirror-" + unique,
                unique + "@example.com", null, "Mirror", UserAccountStatus.ACTIVE));
        return new Account(owner.getId(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
    }

    /**
     * Reads a push request from JSON and applies it as the account, expecting nothing refused.
     *
     * @param account     the account pushing
     * @param requestJson the request body
     */
    private void pushJson(final Account account, final String requestJson) {
        final SyncPushRequestDto request =
                jsonMapper.readValue(requestJson, SyncPushRequestDto.class);
        final SyncPushResultDto result =
                syncPushService.applyPushedOperations(request, account.ownerId());
        assertThat(result.rejected()).isEmpty();
        assertThat(result.remaps()).isEmpty();
    }

    /**
     * Captures the account's snapshot and writes it as the client would receive it.
     *
     * @param account the account
     * @return the snapshot as a JSON tree
     */
    private JsonNode snapshotJson(final Account account) {
        return jsonMapper.valueToTree(
                syncSnapshotService.captureSnapshotForUser(account.ownerId()));
    }

    /**
     * Finds a group in the snapshot.
     *
     * @param snapshot the snapshot
     * @param groupId  the group's identifier
     * @return the group
     * @throws AssertionError when the snapshot does not hold it
     */
    private static JsonNode groupOf(final JsonNode snapshot, final UUID groupId) {
        for (final JsonNode candidate : snapshot.get("groups")) {
            if (groupId.toString().equals(candidate.get("id").asString())) {
                return candidate;
            }
        }
        throw new AssertionError("No group " + groupId + " in " + snapshot.get("groups"));
    }
}
