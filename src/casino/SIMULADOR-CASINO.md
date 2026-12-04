# 🎰 Simulador de Casino

**Ruleta europea multihilo en Java** · 12 jugadores · 1 banca · 4 barreras por ronda · cero espera activa

![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Concurrencia](https://img.shields.io/badge/Concurrencia-Phaser-4B8BBE?style=for-the-badge)
![Thread Safe](https://img.shields.io/badge/Thread--safe-✔-2ea44f?style=for-the-badge)
![Grupo](https://img.shields.io/badge/Equipo-Grupo%203-8A2BE2?style=for-the-badge)

---

## 📑 Índice

- [📖 Descripción](#-descripción)
- [✨ Características](#-características)
- [🎲 Reglas del juego](#-reglas-del-juego)
- [🏗️ Arquitectura](#️-arquitectura)
- [🔄 Protocolo de una ronda](#-protocolo-de-una-ronda)
- [🧵 Decisiones de concurrencia](#-decisiones-de-concurrencia)
- [🚀 Cómo ejecutarlo](#-cómo-ejecutarlo)
- [⚙️ Configuración](#️-configuración)
- [🖥️ Ejemplo de salida](#️-ejemplo-de-salida)
- [📁 Estructura del proyecto](#-estructura-del-proyecto)
- [👥 Equipo](#-equipo)

---

## 📖 Descripción

Simulación de una mesa de **ruleta europea** donde cada participante es un **hilo independiente**. La **Banca** actúa como croupier: dirige las rondas, gira la ruleta y guarda el dinero de la mesa, mientras los **jugadores** apuestan de forma aleatoria hasta que se arruinan, la banca quiebra o se alcanza el límite de rondas.

El objetivo del proyecto es practicar **programación concurrente en Java**: sincronización por fases, exclusión mutua, visibilidad de memoria y ausencia de *deadlocks*.

---

## ✨ Características

| | Característica |
|---|---|
| 🧵 | **13 hilos** concurrentes: 12 jugadores + 1 banca |
| 🚦 | Sincronización por fases con **`Phaser`** |
| 🔒 | Saldo de la banca protegido con **`ReentrantLock` justo** (*fair*) |
| 💤 | **Sin espera activa**: los hilos se bloquean de verdad (`WAITING`) |
| 🧊 | Apuestas **inmutables** gracias a un `record` |
| 🚪 | Los jugadores arruinados se dan de baja del `Phaser` sin bloquear al resto |
| 💥 | La banca puede **quebrar** y cerrar la mesa |
| 🛡️ | Bloque `finally` que garantiza que **nadie queda colgado** |

---

## 🎲 Reglas del juego

La ruleta es la **europea de 37 casillas** (`0` – `36`).

| Tipo de apuesta | Acierta si… | Pago |
|:---:|---|:---:|
| 🔢 `NUMERO` | sale exactamente el número elegido (incluido el `0`) | **35 a 1** |
| ➗ `PAR` | sale un número par distinto de `0` | **1 a 1** |
| ➗ `IMPAR` | sale un número impar | **1 a 1** |

> **Nota:** cuando sale el **0**, las apuestas a `PAR` e `IMPAR` pierden: *gana la banca*.

El premio que cobra un ganador es `importe × (multiplicador + 1)`, es decir, la apuesta devuelta más las ganancias. Si la banca no tiene saldo suficiente, **paga lo que le queda y quiebra**.

---

## 🏗️ Arquitectura

```mermaid
classDiagram
    direction LR
    class Main {
        +main(String[] args)
    }
    class Banca {
        -Phaser fase
        -ReentrantLock lockSaldo
        -long saldo
        +run()
        +recibirApuesta(int)
        +pagar(int) int
        +esperarFase()
        +abandonar()
    }
    class Jugador {
        -int saldo
        +run()
        -generarApuesta() Apuesta
        -liquidar(Apuesta, int)
    }
    class Ruleta {
        +girar() int
        +descipcion(int) String
    }
    class Apuesta {
        <<record>>
        TipoApuesta tipo
        int numero
        int importe
    }
    class TipoApuesta {
        <<enumeration>>
        NUMERO
        PAR
        IMPAR
    }

    Main --> Banca : crea
    Main --> Jugador : crea x12
    Jugador --> Banca : sincroniza y cobra
    Banca --> Ruleta : gira
    Jugador --> Apuesta : genera
    Apuesta --> TipoApuesta
```

| Clase | Responsabilidad |
|---|---|
| **`Main`** | Configura la partida, lanza los hilos y espera a que terminen. |
| **`Banca`** | Croupier (hilo) y recurso compartido: coordina fases y guarda el saldo. |
| **`Jugador`** | Hilo que apuesta, cobra y se retira cuando se queda sin dinero. |
| **`Ruleta`** | Solo genera y describe números. No conoce apuestas ni saldos. |
| **`Apuesta`** | `record` inmutable con tipo, número e importe (con validación). |
| **`TipoApuesta`** | `enum` con los tipos de apuesta y su multiplicador de pago. |

---

## 🔄 Protocolo de una ronda

Cada ronda atraviesa **4 barreras** del `Phaser`. Todos los participantes las cruzan **en el mismo orden**, lo que elimina cualquier riesgo de *deadlock*.

```mermaid
sequenceDiagram
    autonumber
    participant B as 🎩 Banca
    participant J as 🧑 Jugadores (x12)

    Note over B,J: F0 · Apertura de ronda
    B->>J: ¿mesa abierta?
    J->>B: apuestan (recibirApuesta)
    Note over B,J: F1 · Apuestas cerradas
    B->>B: gira la ruleta
    Note over B,J: F2 · Resultado visible
    J->>B: cobran si aciertan (pagar)
    Note over B,J: F3 · Liquidación terminada
    B->>B: imprime estado y decide si cierra
```

| Fase | Qué ocurre |
|:---:|---|
| **F0** | La banca abre la ronda (o avisa del cierre). Los jugadores leen `mesaAbierta()`. |
| **F1** | Todos han apostado. La banca gira la ruleta. |
| **F2** | El resultado ya es visible. Cada jugador liquida su apuesta. |
| **F3** | Todos han cobrado. Los jugadores arruinados se dan de baja. |

La mesa **se cierra** cuando ocurre alguna de estas tres cosas:

1. 💥 La banca **quiebra**.
2. 🔢 Se alcanza el **límite de rondas**.
3. 🪑 **No queda ningún jugador** activo.

---

## 🧵 Decisiones de concurrencia

### ❓ ¿Por qué `Phaser` y no `CyclicBarrier`?

Porque los jugadores eliminados deben **darse de baja** (`arriveAndDeregister`) sin bloquear al resto. Una `CyclicBarrier` tiene un número de participantes fijo y no lo permite.

### 🔒 ¿Por qué un `ReentrantLock` justo en la banca?

- `saldo += x` **no es atómico**, así que se protege con lock.
- `pagar()` comprueba y descuenta **bajo el mismo lock**, evitando el fallo *check-then-act* (dos ganadores gastando el mismo dinero).
- El modo **fair** respeta el orden de llegada y evita la inanición.
- El `unlock()` va siempre en un `finally`.

### 🚧 ¿Cómo se evita el deadlock con los jugadores eliminados?

El jugador arruinado avisa con `jugadorEliminado()` **antes** de la barrera F3 (para que la banca vea el contador actualizado al decidir si cierra) y llama a `abandonar()` **después** de F3 (para no bloquear a nadie).

### 👁️ ¿Y la visibilidad de memoria?

- Los flags compartidos (`quebrada`, `mesaAbierta`, `resultado`) son **`volatile`**.
- El contador de jugadores activos es un **`AtomicInteger`** (sin lock).
- El saldo del jugador usa métodos **`synchronized`**.
- La aleatoriedad usa **`ThreadLocalRandom`**: un generador por hilo, sin contención.

### 🛡️ ¿Qué pasa si algo falla o se interrumpe?

El `finally` de `Banca.run()` cierra la mesa y llama a `fase.forceTermination()`, de modo que **ningún hilo se queda esperando**. Las `InterruptedException` restauran el flag de interrupción en lugar de tragarse la señal.

---

## 🚀 Cómo ejecutarlo

### Requisitos

- ☕ **JDK 17 o superior** (el código usa `record` y `switch` como expresión)

### Compilar y ejecutar

Desde la **raíz del proyecto**:

```bash
# 1. Compilar
javac -encoding UTF-8 -d out src/casino/*.java

# 2. Ejecutar
java -cp out src.casino.Main
```

> **Consejo:** las clases están declaradas en el paquete `src.casino`, por eso la clase principal se invoca como `src.casino.Main`.

---

## ⚙️ Configuración

Todos los parámetros están como constantes al inicio de [`Main.java`](src/casino/Main.java):

| Constante | Valor por defecto | Descripción |
|---|:---:|---|
| `SALDO_INICIAL_BANCA` | `50_000` € | Dinero con el que arranca la banca. |
| `SALDO_INICIAL_JUGADOR` | `1_000` € | Dinero con el que arranca cada jugador. |
| `TOTAL_JUGADORES` | `12` | Número de jugadores (hilos) en la mesa. |
| `TOTAL_RONDAS` | `10` | Límite de rondas antes de cerrar la mesa. |

Y en [`Jugador.java`](src/casino/Jugador.java):

| Constante | Valor | Descripción |
|---|:---:|---|
| `APUESTA_MINIMA` | `1` € | Con menos saldo que esto, el jugador queda eliminado. |
| `APUESTA_MAXIMA` | `50` € | Tope de apuesta por ronda. |

Cada jugador apuesta una cantidad **aleatoria** entre el mínimo y el menor valor entre `APUESTA_MAXIMA` y su saldo, a un tipo y número también aleatorios.

---

## 🖥️ Ejemplo de salida

> Salida **ilustrativa** con el formato real del programa. Los números y el orden de los jugadores varían en cada ejecución al ser concurrente.

```text
==================================
       SIMULADOR DE CASINO
==================================
Jugador-1 se sienta a jugar con 1000 €
Jugador-2 se sienta a jugar con 1000 €
...

=== RONDA 1 ===
[RULETA] La Banca gira la ruleta... ¡Número 17 (IMPAR)!
Jugador-1 apuesta 23 € a IMPAR -> sale 17 y GANA 46 € (saldo: 1023 €)
Jugador-2 apuesta 40 € a NUMERO (8) -> sale 17 y pierde (saldo: 960 €)
Jugador-3 apuesta 12 € a PAR -> sale 17 y pierde (saldo: 988 €)
...
[ESTADO] Saldo Banca: 49.870€ | Jugadores activos en mesa: 12

...

==================================
       FIN DEL SIMULADOR
==================================
Saldo final de la banca: 51.240 €
Rondas jugadas: 10
```

---

## 📁 Estructura del proyecto

```text
GRUPO_3_Simulador-casino/
├── README.MD
└── src/
    └── casino/
        ├── Main.java          # Punto de entrada y configuración
        ├── Banca.java         # Croupier + recurso compartido (Phaser + Lock)
        ├── Jugador.java       # Hilo jugador
        ├── Ruleta.java        # Generador de números
        ├── Apuesta.java       # record inmutable
        └── TipoApuesta.java   # enum de tipos y pagos
```

---

## 👥 Equipo

**Grupo 3**

| Colaborador | GitHub |
|---|---|
| willimun | [@willimun](https://github.com/willimun) |
| nitoestudios | [@nitoestudios](https://github.com/nitoestudios) |
| Elsapete | [@Elsapete](https://github.com/Elsapete) |

Repositorio: [willimun/GRUPO_3_Simulador-casino](https://github.com/willimun/GRUPO_3_Simulador-casino)

---

*Hecho con ☕ y muchos hilos 🧵*
