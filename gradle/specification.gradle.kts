import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

val address = "https://spacetraders.io/SpaceTraders.json"
val testedSha256 = "c07d04f575df43e4d05eea4ba539f2d33ef8c5d9a3c863d49520193ef5431ad8"

tasks.register("downloadSpec") {
    description = "Downloads the official API specification once."
    val spec = file("$rootDir/../docs/reference/SpaceTraders-2.3.0.json")
    outputs.file(spec)
    onlyIf { !spec.exists() }
    doLast {
        val content =
            try {
                URI(address).toURL().openConnection().apply {
                    connectTimeout = 10_000
                    readTimeout = 30_000
                }.getInputStream().use { it.readBytes() }
            } catch (e: java.io.IOException) {
                throw GradleException("Cannot download $address. Check the connection or save the file as $spec", e)
            }
        val sha256 = MessageDigest.getInstance("SHA-256").digest(content).joinToString("") { "%02x".format(it) }
        if (sha256 != testedSha256) {
            logger.warn("The API specification at $address has changed since this version was tested.")
        }
        val part = Files.createTempFile(spec.parentFile.apply { mkdirs() }.toPath(), "spec", ".part")
        Files.write(part, content)
        Files.move(part, spec.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}
