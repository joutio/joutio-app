package com.joutio.presence.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.event.VisitEvent.PlayerWentOffline;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.modulith.test.Scenario;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
class VisitServiceTests {

    @Autowired VisitService visits;

    PlayerIdentifier ada;

    @BeforeEach
    void newPlayer() {
        ada = new PlayerIdentifier(UUID.randomUUID());
    }

    @Test
    void endingAVisitAnnouncesIt(Scenario scenario) {
        scenario.stimulate(() -> visits.end(ada)).andWaitForEventOfType(PlayerWentOffline.class)
                .matching(event -> event.player().equals(ada)).toArriveAndVerify(event ->
                        assertThat(visits.lastSeenAt(ada)).contains(event.at()));
    }

    @Test
    void aDeletedAccountHasNoLastVisit(Scenario scenario) {
        visits.end(ada);
        scenario.publish(new AccountDeleted(new AccountIdentifier(ada.id())))
                .andWaitForStateChange(() -> visits.lastSeenAt(ada), Optional::isEmpty);
    }

    @Test
    void twoDevicesLeavingTogetherEndTheSameVisit() {
        CompletableFuture.allOf(IntStream.range(0, 2).mapToObj(it -> CompletableFuture.runAsync(() -> visits.end(ada)))
                .toArray(CompletableFuture[]::new)).join();
        assertThat(visits.lastSeenAt(ada)).isPresent();
    }
}
