import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Verifica que los conflictos de rutas se detecten antes de escribir archivos. */
class MainTest {
    @TempDir
    Path directorio;

    private static Path crearEnlace(Path enlace, Path original) throws IOException {
        try {
            return Files.createLink(enlace, original);
        } catch (AccessDeniedException | UnsupportedOperationException e) {
            assumeTrue(false, "El entorno impide crear enlaces duros: " + e.getMessage());
            throw e;
        }
    }

    @Test
    void rechazaFuenteComoArchivoDeTokens() throws IOException {
        Path fuente = Files.writeString(directorio.resolve("fuente.txt"), "int", StandardCharsets.UTF_8);
        Path errores = Files.writeString(directorio.resolve("fuente.txt.errores.txt"), "Reporte anterior");

        Path relativa = Path.of("").toAbsolutePath().relativize(fuente);
        IOException error = assertThrows(IOException.class, () -> Main.analizar(relativa, fuente));

        assertTrue(error.getMessage().contains("fuente"));
        assertEquals("int", Files.readString(fuente));
        assertEquals("Reporte anterior", Files.readString(errores));
    }

    @Test
    void rechazaFuenteComoArchivoDeErroresSinCrearTokens() throws IOException {
        Path tokens = directorio.resolve("tokens.txt");
        Path fuente = Files.writeString(directorio.resolve("tokens.txt.errores.txt"), "int");

        IOException error = assertThrows(IOException.class, () -> Main.analizar(fuente, tokens));

        assertTrue(error.getMessage().contains("fuente"));
        assertTrue(error.getMessage().contains("errores"));
        assertEquals("int", Files.readString(fuente));
        assertFalse(Files.exists(tokens));
    }

    @Test
    void conservaTokensExistentesSiFuenteCoincideConErrores() throws IOException {
        Path tokens = Files.writeString(directorio.resolve("tokens.txt"), "Tokens anteriores");
        Path fuente = Files.writeString(directorio.resolve("tokens.txt.errores.txt"), "int");

        assertThrows(IOException.class, () -> Main.analizar(fuente, tokens));

        assertEquals("int", Files.readString(fuente));
        assertEquals("Tokens anteriores", Files.readString(tokens));
    }

    @Test
    void rechazaEnlaceDeTokensAlFuente() throws IOException {
        Path fuente = Files.writeString(directorio.resolve("fuente.txt"), "int");
        Path tokens = crearEnlace(directorio.resolve("tokens.txt"), fuente);
        Path errores = directorio.resolve("tokens.txt.errores.txt");

        assertThrows(IOException.class, () -> Main.analizar(fuente, tokens));

        assertEquals("int", Files.readString(fuente));
        assertEquals("int", Files.readString(tokens));
        assertFalse(Files.exists(errores));
    }

    @Test
    void rechazaEnlaceDeErroresAlFuente() throws IOException {
        Path fuente = Files.writeString(directorio.resolve("fuente.txt"), "int");
        Path tokens = Files.writeString(directorio.resolve("tokens.txt"), "Tokens anteriores");
        Path errores = crearEnlace(directorio.resolve("tokens.txt.errores.txt"), fuente);

        assertThrows(IOException.class, () -> Main.analizar(fuente, tokens));

        assertEquals("int", Files.readString(fuente));
        assertEquals("int", Files.readString(errores));
        assertEquals("Tokens anteriores", Files.readString(tokens));
    }

    @Test
    void rechazaEnlaceEntreTokensYErrores() throws IOException {
        Path fuente = Files.writeString(directorio.resolve("fuente.txt"), "int");
        Path tokens = Files.writeString(directorio.resolve("tokens.txt"), "Tokens anteriores");
        Path errores = crearEnlace(directorio.resolve("tokens.txt.errores.txt"), tokens);

        IOException error = assertThrows(IOException.class, () -> Main.analizar(fuente, tokens));

        assertTrue(error.getMessage().contains("tokens"));
        assertTrue(error.getMessage().contains("errores"));
        assertEquals("int", Files.readString(fuente));
        assertEquals("Tokens anteriores", Files.readString(tokens));
        assertEquals("Tokens anteriores", Files.readString(errores));
    }

    @Test
    void permiteTresArchivosDistintos() throws IOException {
        Path fuente = Files.writeString(directorio.resolve("fuente.txt"), "¡ a != b ! int");
        Path tokens = Files.writeString(directorio.resolve("tokens.txt"), "Tokens anteriores");
        Path errores = Files.writeString(directorio.resolve("tokens.txt.errores.txt"), "Reporte anterior");

        assertEquals(0, Main.analizar(fuente, tokens));

        assertEquals("¡ a != b ! int", Files.readString(fuente));
        assertEquals("TIPO\tLEXEMA\tLINEA\tCOLUMNA" + System.lineSeparator()
                + "INT\tint\t1\t12" + System.lineSeparator(), Files.readString(tokens));
        assertEquals("", Files.readString(errores));
    }

    @Test
    void rechazaEnlaceSimbolicoDeErroresAUnaSalidaInexistente() throws IOException {
        Path fuente = Files.writeString(directorio.resolve("fuente.txt"), "int");
        Path tokens = directorio.resolve("tokens.txt");
        Path errores = directorio.resolve("tokens.txt.errores.txt");
        try {
            Files.createSymbolicLink(errores, tokens);
        } catch (IOException | UnsupportedOperationException e) {
            assumeTrue(false, "El entorno impide crear enlaces simbólicos: " + e.getMessage());
        }

        assertThrows(IOException.class, () -> Main.analizar(fuente, tokens));

        assertEquals("int", Files.readString(fuente));
        assertFalse(Files.exists(tokens, LinkOption.NOFOLLOW_LINKS));
        assertTrue(Files.isSymbolicLink(errores));
    }
}
