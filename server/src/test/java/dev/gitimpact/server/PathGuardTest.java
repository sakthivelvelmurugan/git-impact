package dev.gitimpact.server;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PathGuardTest { @Test void normalizedTraversalDoesNotStartWithRoot(){var root=java.nio.file.Path.of("/imports").toAbsolutePath();assertFalse(java.nio.file.Path.of("/imports/../secrets").toAbsolutePath().normalize().startsWith(root));} }