package dev.gitimpact.server;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class PathGuardTest {
 @Test void normalizedTraversalIsRejected() throws Exception {
  Path root=Files.createTempDirectory("gitimpact-root");
  Path outside=Files.createTempDirectory("gitimpact-outside");
  Path traversal=root.getParent().resolve(outside.getFileName());
  assertThrows(IllegalArgumentException.class,()->PathGuard.resolve(root,traversal));
 }
 @Test void symlinkEscapeIsRejectedWhenSupported() throws Exception {
  Path root=Files.createTempDirectory("gitimpact-root");
  Path outside=Files.createTempDirectory("gitimpact-outside");
  Path link=root.resolve("linked");
  try{Files.createSymbolicLink(link,outside);}catch(UnsupportedOperationException|java.io.IOException e){return;}
  assertThrows(IllegalArgumentException.class,()->PathGuard.resolve(root,link));
 }
}