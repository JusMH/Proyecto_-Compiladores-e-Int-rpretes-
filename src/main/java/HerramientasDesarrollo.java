import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

import java_cup.runtime.Symbol;
import jflex.exceptions.SilentExit;

/** Utilidades independientes para regenerar y probar el scanner durante el desarrollo. */
public class HerramientasDesarrollo {
    private static final String ESPECIFICACION_JFLEX = "src/main/jflex/Lexer.flex";
    private static final String ESPECIFICACION_CUP = "src/main/cup/Parser.cup";
    private static final String DIRECTORIO_JAVA = "src/main/java";

    public static void main(String[] args) {
        try (Scanner consola = new Scanner(System.in, StandardCharsets.UTF_8)) {
            while (true) {
                mostrarMenu();
                if (!consola.hasNextLine()) {
                    return;
                }

                String opcion = consola.nextLine().trim();
                switch (opcion) {
                    case "1", "2", "3" -> {
                        try {
                            generar(opcion);
                        } catch (Exception error) {
                            System.err.println("Generación interrumpida: " + error);
                            System.exit(1);
                        }
                        // Una sesión de generación termina antes de volver a usar Lexer.
                        return;
                    }
                    case "4" -> probarScanner(consola);
                    case "0" -> {
                        return;
                    }
                    default -> System.out.println("Opción inválida. Introduce un número del 0 al 4.");
                }
            }
        }
    }

    private static void mostrarMenu() {
        System.out.println("""

                Herramientas de desarrollo
                1. Generar el analizador léxico (JFlex)
                2. Generar el parser y los terminales (CUP)
                3. Generar todos los archivos
                4. Probar el analizador léxico
                0. Salir""");
        System.out.print("Opción: ");
    }

    /** Comprueba las rutas relativas a la raíz y ejecuta cada generador una sola vez. */
    private static void generar(String opcion) throws Exception {
        boolean generarCup = opcion.equals("2") || opcion.equals("3");
        boolean generarJflex = opcion.equals("1") || opcion.equals("3");

        if (!Files.isRegularFile(Path.of("pom.xml")) || !Files.isDirectory(Path.of(DIRECTORIO_JAVA))) {
            throw new IOException("Ejecuta la herramienta desde la raíz del proyecto Maven.");
        }
        // CUP 11b usa la codificación predeterminada de Java para sus archivos.
        if (!Charset.defaultCharset().equals(StandardCharsets.UTF_8)) {
            throw new IOException("Inicia Java con -Dfile.encoding=UTF-8 para generar los archivos.");
        }
        if (generarCup) {
            verificarEntrada(ESPECIFICACION_CUP);
        }
        if (generarJflex) {
            verificarEntrada(ESPECIFICACION_JFLEX);
        }

        // CUP puede invocar System.exit en caso de error. El aviso debe verse antes.
        System.out.println("Después de generar, recompila el proyecto antes de probar el scanner actualizado.");
        if (generarCup) {
            generarCup();
        }
        if (generarJflex) {
            generarJflex();
        }
        System.out.println("Generación completada. Recompila el proyecto y vuelve a ejecutar la herramienta.");
    }

    private static void verificarEntrada(String ruta) throws IOException {
        if (!Files.isRegularFile(Path.of(ruta)) || !Files.isReadable(Path.of(ruta))) {
            throw new IOException("No se puede leer la especificación: " + ruta);
        }
    }

    /** CUP retorna al finalizar correctamente; algunos errores terminan la JVM. */
    private static void generarCup() throws Exception {
        String[] argumentos = {
                "-destdir", DIRECTORIO_JAVA,
                "-parser", "parser", "-symbols", "sym", ESPECIFICACION_CUP
        };
        java_cup.Main.main(argumentos);
    }

    /** generate() permite recibir las excepciones de JFlex sin usar su main de consola. */
    private static void generarJflex() throws IOException {
        String[] argumentos = {
                "--encoding", "UTF-8", "--nobak", "-d", DIRECTORIO_JAVA, ESPECIFICACION_JFLEX
        };
        try {
            // El main oficial de JFlex inicializa estas opciones antes de generate().
            jflex.core.OptionUtils.setDefaultOptions();
            jflex.Main.generate(argumentos);
        } catch (SilentExit e) {
            throw new IOException("JFlex terminó antes de completar la generación (código " + e.exitCode() + ").", e);
        }
        // GeneratorException (RuntimeException) se propaga al manejo de errores del menú.
    }

    /**
     * Permite probar interactivamente el analizador léxico.
     * Lee varias líneas hasta encontrar el marcador :fin.
     * Muestra los tokens con su lexema, línea y columna.
     *
     * Actualmente, el análisis se interrumpe al encontrar
     * el primer error léxico.
     *
     * @param consola Scanner utilizado para recibir la entrada.
     */
    private static void probarScanner(Scanner consola) {
        System.out.println("Introduce el texto. Escribe :fin en una línea aparte para analizarlo.");
        List<String> lineas = new ArrayList<>();
        while (consola.hasNextLine()) {
            String linea = consola.nextLine();
            if (linea.equals(":fin")) {
                break;
            }
            lineas.add(linea);
        }

        Lexer lexer = new Lexer(new StringReader(String.join("\n", lineas)));
        System.out.printf("%s\t%s\t%s\t%s%n", "Terminal", "Lexema", "Línea", "Columna");
        try {
            Symbol token = lexer.next_token();
            while (token.sym != sym.EOF) {
                System.out.printf("%s\t%s\t%d\t%d%n", sym.terminalNames[token.sym], token.value,
                        token.left + 1, token.right + 1);
                token = lexer.next_token();
            }
            System.out.println("Fin de la entrada.");
        } catch (IllegalArgumentException e) {
            System.out.println("Error léxico (mensaje original, posiciones desde cero): " + e.getMessage());
        } catch (IOException e) {
            System.out.println("Error al leer la entrada: " + e.getMessage());
        }
    }
}
