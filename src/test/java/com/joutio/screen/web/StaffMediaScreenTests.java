package com.joutio.screen.web;

import static com.joutio.media.MinioTestcontainersConfiguration.BUCKET;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.jayway.jsonpath.JsonPath;
import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.media.Images;
import com.joutio.media.MinioTestcontainersConfiguration;
import com.joutio.media.service.MediaService;
import com.joutio.media.valueobject.UploadedMedia;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import java.awt.Color;
import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

/** Modération › Médias, vue d'un client HTTP : chercher, filtrer, trier et compter les images stockées. */
@Import({TestcontainersConfiguration.class, MinioTestcontainersConfiguration.class})
@SpringBootTest
@AutoConfigureMockMvc
class StaffMediaScreenTests {

    @Autowired MockMvcTester mvc;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired MediaService media;
    @Autowired S3Client s3;
    @Autowired JdbcClient jdbc;

    final UUID ada = UUID.randomUUID();
    String pseudonym;
    String uploaded;
    String orphan = "uploads/orphan.jpg";
    String seed = "wikipedia/seed.jpg";

    @BeforeEach
    void threeStoredImages() throws Exception {
        MinioTestcontainersConfiguration.emptyBucket(s3);
        jdbc.sql("delete from media_asset").update();
        accounts.register(new AccountIdentifier(ada), new Email(ada + "@joutio.test"), null);
        await().atMost(Duration.ofSeconds(5)).until(() -> players.find(new PlayerIdentifier(ada)).isPresent());
        accounts.grantStaff(new AccountIdentifier(ada));
        pseudonym = players.find(new PlayerIdentifier(ada)).orElseThrow().getPseudonym().pseudonym();
        object(seed, 5000);
        nextSecond();
        object(orphan, 10);
        nextSecond();
        UploadedMedia sent = media.upload(new AccountIdentifier(ada), Images.png(40, 40, Color.RED), true, null, null);
        uploaded = sent.url().substring(MinioTestcontainersConfiguration.BASE_URL.length());
    }

    @Test
    void theMostRecentComeFirstWithTheirUploaders() throws Exception {
        MvcTestResult answer = list("");

        assertThat(answer).hasStatusOk();
        assertThat(keys(answer)).containsExactly(uploaded, orphan, seed);
        assertThat(read(answer, "$.media.totalElements")).isEqualTo("3");
        assertThat(read(answer, "$.media.content[0].uploaders[0].player.pseudonym")).isEqualTo(pseudonym);
        assertThat(read(answer, "$.media.content[0].origin")).isEqualTo("UPLOAD");
        assertThat(read(answer, "$.truncated")).isEqualTo("false");
    }

    @Test
    void theImagesAreSortedByDateOrByWeight() throws Exception {
        assertThat(keys(list("?sort=OLDEST"))).containsExactly(seed, orphan, uploaded);
        assertThat(keys(list("?sort=HEAVIEST")).getFirst()).isEqualTo(seed);
        assertThat(keys(list("?sort=LIGHTEST")).getFirst()).isEqualTo(orphan);
    }

    @Test
    void theFiltersAddUp() throws Exception {
        assertThat(keys(list("?origin=UPLOAD"))).containsExactly(uploaded, orphan);
        assertThat(keys(list("?usage=SHOWN"))).isEmpty();
        assertThat(keys(list("?usage=UNUSED"))).hasSize(3);
        assertThat(keys(list("?origin=UPLOAD&q=ORPHAN"))).containsExactly(orphan);
    }

    @Test
    void theSearchReadsTheUploadersPseudonymToo() throws Exception {
        assertThat(keys(list("?q=" + pseudonym.toUpperCase()))).containsExactly(uploaded);
    }

    @Test
    void anImageOfADeletedAccountIsFound() throws Exception {
        UploadedMedia gone = media.upload(new AccountIdentifier(UUID.randomUUID()), Images.png(30, 30, Color.BLUE), true, null, null);
        String key = gone.url().substring(MinioTestcontainersConfiguration.BASE_URL.length());

        MvcTestResult answer = list("?deletedUploader=true");

        assertThat(keys(answer)).containsExactly(key);
        assertThat(answer).bodyJson().extractingPath("$.media.content[0].uploaders[0].player").isNull();
    }

    @Test
    void theCountAndThePagesCoverWhatTheFiltersKeep() throws Exception {
        MvcTestResult second = list("?size=2&page=1");

        assertThat(keys(second)).containsExactly(seed);
        assertThat(read(second, "$.media.totalElements")).isEqualTo("3");
        assertThat(read(second, "$.media.totalPages")).isEqualTo("2");
    }

    @Test
    void oneImageIsReadByItsKey() throws Exception {
        MvcTestResult answer = admin("/api/admin/screens/media/object?key=" + uploaded);

        assertThat(answer).hasStatusOk();
        assertThat(read(answer, "$.key")).isEqualTo(uploaded);
        assertThat(admin("/api/admin/screens/media/object?key=uploads/none.jpg")).hasStatus(404);
    }

    private void object(String key, int size) {
        s3.putObject(put -> put.bucket(BUCKET).key(key), RequestBody.fromBytes(new byte[size]));
    }

    /** Le stockage date ses objets à la seconde. */
    private static void nextSecond() throws InterruptedException {
        Thread.sleep(1100);
    }

    private MvcTestResult list(String query) {
        return admin("/api/admin/screens/media/objects" + query);
    }

    private MvcTestResult admin(String path) {
        return mvc.get().uri(path)
                .with(jwt().jwt(it -> it.subject(ada.toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .exchange();
    }

    private static List<String> keys(MvcTestResult result) throws UnsupportedEncodingException {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.media.content[*].key");
    }

    private static String read(MvcTestResult result, String path) throws UnsupportedEncodingException {
        return JsonPath.read(result.getResponse().getContentAsString(), path).toString();
    }
}
