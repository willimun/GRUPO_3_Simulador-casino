package src.casino;
import java.util.ArrayList;
import java.util.List;
/**
  Clase principal del simulador de casino.
 
  <p>Se encarga de configurar la partida, crear la banca y los
  jugadores, preparar sus respectivos hilos y poner en marcha
  la simulación.</p>
 
  <p>La coordinación de las rondas y la sincronización entre
  los participantes se delega en la clase {@link Banca},
  que utiliza un {@link java.util.concurrent.Phaser}.</p>
 
  <p>Al finalizar, espera a que todos los hilos terminen y
  muestra el estado final de la simulación.</p>
  @author Equipo 3
 */
public class Main {
    /*=====================================
            CONFIGURACIÓN DEL CASINO
    =====================================*/
/**
  Cantidad de dinero con la que comienza la banca.
  Se utiliza como saldo inicial para realizar los pagos
  de los premios a los jugadores.
 */ private static final long SALDO_INICIAL_BANCA = 50_000;  
/**
  Cantidad de dinero con la que comienza cada jugador.
  Este saldo se asigna al crear cada instancia de {@link Jugador}.
 */ private static final int SALDO_INICIAL_JUGADOR = 1_000;
/**
  Número total de jugadores que participan en la simulación.
  Este valor también se utiliza al crear la banca para
  configurar los participantes registrados en el {@link java.util.concurrent.Phaser}.
 */ private static final int TOTAL_JUGADORES = 12;
/**
  Número máximo de rondas que puede jugar la banca antes de cerrar la mesa.
 */ private static final int TOTAL_RONDAS = 10;
    /*===============================
        ARRANQUE DEL SIMULADOR
    ===============================*/
/**
  Punto de entrada del simulador de casino.

  <p>Inicializa la banca, crea los jugadores y sus respectivos
  hilos, inicia la ejecución concurrente y espera a que todos
  los participantes finalicen.</p>
  <p>Si el hilo principal es interrumpido durante la espera,
  transmite la interrupción a los demás hilos y restaura
  su estado de interrupción.</p>
  <p>Finalmente, muestra el saldo restante de la banca y
  el número de rondas completadas.</p>
  @param args argumentos recibidos al ejecutar el programa.No se utilizan en esta aplicación.
 */
    public static void main(String[] args) {
        System.out.println("==================================");
    System.out.println("       SIMULADOR DE CASINO");
    System.out.println("==================================");
        /*---------------------------------
            CREACIÓN DE LA BANCA
        ---------------------------------*/
/*
  Se crea la banca con su saldo inicial, el número de jugadores,
  el límite de rondas y una pausa de 0 milisegundos entre rondas.
  La banca se encargará de coordinar las fases de cada ronda
  mediante el Phaser.
 */
    Banca banca = new Banca( SALDO_INICIAL_BANCA,TOTAL_JUGADORES,TOTAL_RONDAS,0);
        /*---------------------------------
            CREACIÓN DE LOS JUGADORES
        ---------------------------------*/
/*
  Se crea una lista para almacenar los hilos de los jugadores.
  Esto permite iniciar todos los participantes y esperar
  posteriormente a que cada uno finalice su ejecución.
 */
        List<Thread> hilosJugadores = new ArrayList<>();
/*
  Se crean los 12 jugadores mediante un bucle.
  Cada jugador recibe un identificador, su saldo inicial
  y una referencia a la misma banca para poder interactuar
  con ella durante las rondas.
 */
    for (int i = 1; i <= TOTAL_JUGADORES; i++) {
        Jugador jugador = new Jugador("Jugador-" + i,SALDO_INICIAL_JUGADOR,banca);

/*Cada jugador se asocia a un hilo independiente.
  De esta forma, los participantes pueden ejecutar sus
  acciones concurrentemente y sincronizarse con la banca.*/
        Thread hilo = new Thread(jugador, "Jugador-" + i);
        hilosJugadores.add(hilo);}
        /*-----------------------------------------
             ARRANQUE DE TODOS LOS HILOS
        -----------------------------------------*/
/*Se crea el hilo encargado de ejecutar la banca.
  Este participante dirige las rondas, gira la ruleta
  y coordina las fases de sincronización con los jugadores.*/
    Thread hiloBanca = new Thread(banca, "Banca");
/*Se inician todos los hilos de los jugadores.
  El método start() permite que cada jugador comience
  su ejecución de forma independiente.*/
    for (Thread hilo : hilosJugadores) {hilo.start();}
/*Se inicia el hilo de la banca, que comienza a coordinar
 las rondas con los jugadores mediante el Phaser.*/
    hiloBanca.start();
        /*-------------------------------
            ESPERA DE FINALIZACIÓN
        -------------------------------*/
/*
  El hilo principal espera a que terminen todos los jugadores
  y la banca mediante join().
  Así se evita mostrar los resultados finales mientras
  la simulación todavía está en ejecución.
 */
        try {
        for (Thread hilo : hilosJugadores) {hilo.join();}
        hiloBanca.join();
/*Si el hilo principal es interrumpido durante la espera,
 se restaura su estado de interrupción y se solicita
 la interrupción de los hilos de los jugadores y de la banca.*/
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        for (Thread hilo : hilosJugadores) {hilo.interrupt();}
        hiloBanca.interrupt();
    }
        /*-----------------------------------
             CIERRE DEL SIMULADOR
        ------------------------------------*/
/* Se muestran los resultados finales de la simulación:
 el saldo que conserva la banca y el número de rondas
 que se han completado.*/
    System.out.println("\n==================================");
    System.out.println("       FIN DEL SIMULADOR");
    System.out.println("==================================");
    System.out.println("Saldo final de la banca: "
            + Banca.eur(banca.getSaldo()) + " €");
    System.out.println("Rondas jugadas: "
            + banca.getRondasJugadas());
    }
}