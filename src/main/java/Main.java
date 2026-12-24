import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;

import java_cup.runtime.Symbol;

/** Punto de entrada del analizador léxico. */
public class Main {

    /**
     * Objetivo: analizar un archivo fuente.
     * Entradas: args[0] = archivo fuente; args[1] (opcional) = archivo de tokens.
     * Salidas: archivo de tokens y, junto a él, "<salida>.errores.txt".
     * Restricciones: los archivos se leen y escriben en UTF-8.
     */
    public static void main(String[] args) {
        if (args.length < 1 || args.length > 2) {
            System.err.println("Uso: java Main <archivo_fuente> [archivo_tokens]");
            System.exit(2);
        }
        Path fuente = Path.of(args[0]);
        Path salida = Path.of(args.length == 2 ? args[1] : "tokens.txt");
        try {
            int errores = analizar(fuente, salida);
            System.out.println("Tokens escritos en " + salida + ". Errores léxicos: " + errores);
        } catch (CharacterCodingException e) {
            System.err.println("El archivo fuente no está codificado en UTF-8: " + fuente);
            System.exit(1);
        } catch (IOException e) {
            System.err.println("Error de archivo: " + e);
            System.exit(1);
        }
    }

    /**
     * Objetivo: escribir los tokens y errores del archivo fuente.
     * Entradas: rutas del fuente y de la salida (los tres archivos deben ser distintos).
     * Salidas: cantidad de errores léxicos.
     * Restricciones: líneas y columnas se escriben comenzando en 1.
     */
    static int analizar(Path fuente, Path salida) throws IOException {
        Path rutaErrores = Path.of(salida + ".errores.txt");
        verificarDestino(salida);
        verificarDestino(rutaErrores);
        verificarRutasDistintas(fuente, salida, "El archivo de tokens no puede ser el mismo archivo fuente.");
        verificarRutasDistintas(fuente, rutaErrores, "El archivo de errores no puede ser el mismo archivo fuente.");
        verificarRutasDistintas(salida, rutaErrores, "Los archivos de tokens y de errores deben ser distintos.");

        try (BufferedReader lector = Files.newBufferedReader(fuente, StandardCharsets.UTF_8)) {
            // Omite la marca BOM que agregan algunos editores.
            lector.mark(1);
            if (lector.read() != '\uFEFF') {
                lector.reset();
            }
            Lexer lexer = new Lexer(lector);
            try (PrintWriter tokens = new PrintWriter(Files.newBufferedWriter(salida, StandardCharsets.UTF_8))) {
                tokens.printf(Locale.ROOT, "%-22s %10s %10s   %s%n", "TIPO", "LINEA", "COLUMNA", "LEXEMA");
                for (Symbol t = lexer.next_token(); t.sym != sym.EOF; t = lexer.next_token()) {
                    String lexema = t.value.toString().replace("\t", "\\t");
                    tokens.printf(Locale.ROOT, "%-22s %10d %10d   %s%n",
                            sym.terminalNames[t.sym], t.left + 1, t.right + 1, lexema);
                }
                if (tokens.checkError()) {
                    throw new IOException("No se pudo escribir " + salida);
                }
            }
            try (PrintWriter reporte = new PrintWriter(Files.newBufferedWriter(rutaErrores, StandardCharsets.UTF_8))) {
                for (Lexer.ErrorLexico e : lexer.getErrores()) {
                    String linea = "Línea " + e.linea() + ", columna " + e.columna() + ": "
                            + e.motivo() + ": " + e.lexema();
                    reporte.println(linea);
                    System.err.println(linea);
                }
                if (reporte.checkError()) {
                    throw new IOException("No se pudo escribir " + rutaErrores);
                }
            }
            return lexer.getErrores().size();
        }
    }

    /** Rechaza enlaces sin destino existente antes de que una escritura pueda crearlo. */
    private static void verificarDestino(Path ruta) throws IOException {
        if (Files.notExists(ruta) && !Files.notExists(ruta, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("No se puede resolver el archivo de salida: " + ruta);
        }
    }

    /** Compara la identidad de archivos existentes y las rutas normalizadas de los demás. */
    private static void verificarRutasDistintas(Path primera, Path segunda, String mensaje) throws IOException {
        boolean mismoArchivo;
        if (!Files.notExists(primera) && !Files.notExists(segunda)) {
            mismoArchivo = Files.isSameFile(primera, segunda);
        } else {
            mismoArchivo = primera.toAbsolutePath().normalize().equals(segunda.toAbsolutePath().normalize());
        }
        if (mismoArchivo) {
            throw new IOException(mensaje);
        }
    }
}
