# Plantillas de Patrones GoF con `jpatterns` — Kit de Supervivencia

> **Artefacto Maven**: `org.jpatterns:jpatterns:0.0.1` · **Paquete de anotaciones**: `org.jpatterns.gof.*`
> Todas las plantillas son **Java 17+ íntegras, compilables y sin `// TODO`**, anotadas con todos sus roles exactos y precedidas de un **enunciado tipo examen** para identificar rápidamente qué patrón aplicar.

```xml
<dependency>
    <groupId>org.jpatterns</groupId>
    <artifactId>jpatterns</artifactId>
    <version>0.0.1</version>
</dependency>
```

> **Nota sobre atributos opcionales en `jpatterns`**: todas las anotaciones de rol (por ejemplo `@StatePattern.Context`) compilan sin argumentos, pero aceptan opcionalmente `comment = "..."` y `participants = { ... }` si el enunciado pide documentar participantes adicionales.

---

## Tabla de decisión rápida (Problema → Patrón → Intención)

| Pista en el enunciado / Problema | Patrón | Categoría | Intención GoF | Roles `jpatterns` |
| :--- | :--- | :--- | :--- | :--- |
| "El objeto cambia de comportamiento según su estado interno y transiciona entre estados (`DRAFT → PAID → SHIPPED`), elimina el `switch`/`if` de estados" | [**State**](#1-state) | Comportamiento | Permitir que un objeto altere su comportamiento cuando cambia su estado interno; parecerá cambiar de clase. | `Context`, `State`, `ConcreteState` |
| "Varios algoritmos intercambiables para calcular/ordenar/validar; el cliente elige o cambia la política en tiempo de ejecución" | [**Strategy**](#2-strategy) | Comportamiento | Definir una familia de algoritmos, encapsular cada uno y hacerlos intercambiables independientemente del cliente. | `Context`, `Strategy`, `ConcreteStrategy`, `StrategyField` |
| "Construcción paso a paso de un objeto complejo con muchas partes opcionales o distintas representaciones con el mismo proceso" | [**Builder**](#3-builder) | Creacional | Separar la construcción de un objeto complejo de su representación para que el mismo proceso cree distintas representaciones. | `Director`, `Builder`, `ConcreteBuilder`, `Product` |
| "Crear nuevos objetos clonando una instancia base ya configurada (con copia profunda) sin acoplarse a subclases concretas" | [**Prototype**](#4-prototype) | Creacional | Especificar los tipos de objetos a crear mediante una instancia prototípica y crear nuevos objetos copiándola. | `Prototype`, `ConcretePrototype`, `Operation` |
| "Encapsular peticiones/acciones como objetos para ejecutarlas, guardar historial, encolarlas o soportar deshacer (`undo`)" | [**Command**](#5-command) | Comportamiento | Encapsular una solicitud como un objeto, permitiendo parametrizar clientes, encolar, registrar y deshacer operaciones. | `Command`, `ConcreteCommand`, `Invoker`, `Receiver` |
| "Añadir responsabilidades o filtros apilables dinámicamente (cifrado, compresión, log, extras) sin explosión de subclases" | [**Decorator**](#6-decorator) | Estructural | Adjuntar dinámicamente responsabilidades adicionales a un objeto como alternativa flexible a la herencia. | `Component`, `ConcreteComponent`, `Decorator`, `ConcreteDecorator` |
| "Estructura en árbol (parte-todo) donde hojas y contenedores compuestos se tratan de forma uniforme (carpetas, partidas, menús)" | [**Composite**](#7-composite) | Estructural | Componer objetos en estructuras de árbol para representar jerarquías parte-todo y tratar objetos individuales y compuestos uniformemente. | `Component`, `Leaf`, `Composite` |
| "Miles de objetos finos con datos repetidos; reducir RAM compartiendo estado intrínseco inmutable y pasando el extrínseco por parámetro" | [**Flyweight**](#8-flyweight) | Estructural | Usar compartición para soportar eficientemente grandes cantidades de objetos de grano fino. | `Flyweight`, `ConcreteFlyweight`, `FlyweightFactory` |
| "Controlar el acceso a un objeto costoso, remoto o protegido (carga diferida / *lazy*, permisos, caché o auditoría) tras la misma interfaz" | [**Proxy**](#9-proxy) | Estructural | Proporcionar un sustituto o representante de otro objeto para controlar el acceso a este. | `Subject`, `RealSubject`, `Proxy` |
| "Separar datos y lógica de negocio (Model), presentación (View) y manejo de entrada/flujo (Controller) con actualización automática de vistas" | [**Model-View-Controller (MVC)**](#10-model-view-controller-mvc) | Arquitectónico / Compuesto | Desacoplar el estado y la lógica de negocio de su representación visual y del control de entrada del usuario. | *(Arquitectónico; usa `ObserverPattern` para Model → View)* |

---

## Comparativas trampa de examen (¿Cuál elijo?)

| Duda clásica | Clave para diferenciar en 5 segundos |
| :--- | :--- |
| **State vs Strategy** | Tienen UML casi idéntico, pero **en State los estados conocen las transiciones** (el `ConcreteState` suele llamar a `context.setState(nuevoEstado)` siguiendo un ciclo de vida); **en Strategy el cliente inyecta/cambia el algoritmo** y las estrategias son independientes entre sí (no transicionan unas a otras). |
| **Decorator vs Proxy** | **Decorator** envuelve un `Component` para **añadir comportamiento apilable** y normalmente recibe el objeto envuelto por constructor desde el cliente (`new A(new B(base))`). **Proxy** controla el **acceso** al objeto real (permisos, lazy loading, caché, remoto) y suele gestionar o instanciar el ciclo de vida del sujeto real. |
| **Decorator vs Composite** | Ambos implementan `Component` y contienen `Component`, pero **Decorator envuelve 1 solo `Component`** para añadirle funcionalidad, mientras que **Composite agrupa `0..N` `Component`** (`List<Component>`) para formar un árbol parte-todo. |
| **Builder vs Prototype** | **Builder** ensambla un objeto complejo **paso a paso** desde cero (y opcionalmente un `Director` define recetas preestablecidas). **Prototype** crea un objeto nuevo **clonando** una instancia ya existente (ideal cuando crear desde cero es costoso o el usuario duplica plantillas). |
| **Command vs Strategy** | **Command** modela **qué acción ejecutar** sobre un `Receiver` (permite colas, historial, macros y `undo()`). **Strategy** modela **cómo ejecutar un algoritmo** intercambiable (ej. cálculo de precio o compresión) sin concepto de receptor ni deshacer. |
| **Flyweight vs Singleton** | **Singleton** garantiza **1 única instancia** global de una clase. **Flyweight** mantiene un **pool de N instancias compartidas** indexadas por clave intrínseca (en `ConcurrentHashMap`) y recibe el estado extrínseco (posición, coordenadas, contexto) en cada llamada. |
| **MVC vs Observer** | **Observer** solo resuelve notificaciones 1→N cuando cambia un sujeto. **MVC** es un patrón arquitectónico más amplio que separa **Model** (datos/reglas), **View** (presentación) y **Controller** (entrada/coordinación), apoyándose normalmente en **Observer** para que el Model notifique a sus Views sin acoplarse a ellas. |

---

## 1. State

> **Roles**: `@StatePattern.Context` · `@StatePattern.State` · `@StatePattern.ConcreteState`

```java
package com.acme.patterns.state;

import java.util.Objects;
import org.jpatterns.gof.StatePattern;

/*
 * ENUNCIADO:
 * Un paquete de mensajería (`ParcelContext`) atraviesa los estados PENDING -> IN_TRANSIT -> DELIVERED.
 * - En PENDING: `advance()` lo pasa a IN_TRANSIT; `cancel()` lo marca como cancelado (CANCELLED).
 * - En IN_TRANSIT: `advance()` lo pasa a DELIVERED; `cancel()` lanza `IllegalStateException` porque
 *   ya está en reparto.
 * - En DELIVERED y CANCELLED (estados terminales): ni `advance()` ni `cancel()` están permitidos y
 *   deben lanzar `IllegalStateException`.
 * Refactorice la lógica eliminando cualquier `switch`/`if` sobre enums de estado aplicando el patrón
 * State y anotando todos los participantes con `org.jpatterns.gof.StatePattern`.
 */

@StatePattern.State
public interface ParcelState {
    String name();
    void advance(ParcelContext context);
    void cancel(ParcelContext context);
}

@StatePattern.Context
public class ParcelContext {

    private final String trackingCode;
    private ParcelState state;

    public ParcelContext(String trackingCode) {
        this.trackingCode = Objects.requireNonNull(trackingCode, "trackingCode must not be null");
        this.state = new PendingState();
    }

    public void advance() {
        state.advance(this);
    }

    public void cancel() {
        state.cancel(this);
    }

    void transitionTo(ParcelState nextState) {
        this.state = Objects.requireNonNull(nextState, "nextState must not be null");
    }

    public String getTrackingCode() {
        return trackingCode;
    }

    public String getCurrentStateName() {
        return state.name();
    }
}

@StatePattern.ConcreteState
public class PendingState implements ParcelState {

    @Override
    public String name() {
        return "PENDING";
    }

    @Override
    public void advance(ParcelContext context) {
        context.transitionTo(new InTransitState());
    }

    @Override
    public void cancel(ParcelContext context) {
        context.transitionTo(new CancelledState());
    }
}

@StatePattern.ConcreteState
public class InTransitState implements ParcelState {

    @Override
    public String name() {
        return "IN_TRANSIT";
    }

    @Override
    public void advance(ParcelContext context) {
        context.transitionTo(new DeliveredState());
    }

    @Override
    public void cancel(ParcelContext context) {
        throw new IllegalStateException("Cannot cancel parcel " + context.getTrackingCode() + " while in transit");
    }
}

@StatePattern.ConcreteState
public class DeliveredState implements ParcelState {

    @Override
    public String name() {
        return "DELIVERED";
    }

    @Override
    public void advance(ParcelContext context) {
        throw new IllegalStateException("Parcel " + context.getTrackingCode() + " is already delivered");
    }

    @Override
    public void cancel(ParcelContext context) {
        throw new IllegalStateException("Cannot cancel delivered parcel " + context.getTrackingCode());
    }
}

@StatePattern.ConcreteState
public class CancelledState implements ParcelState {

    @Override
    public String name() {
        return "CANCELLED";
    }

    @Override
    public void advance(ParcelContext context) {
        throw new IllegalStateException("Cannot advance cancelled parcel " + context.getTrackingCode());
    }

    @Override
    public void cancel(ParcelContext context) {
        throw new IllegalStateException("Parcel " + context.getTrackingCode() + " is already cancelled");
    }
}
```

> **Uso rápido**:
> ```java
> ParcelContext parcel = new ParcelContext("TRK-001");
> parcel.advance(); // PENDING -> IN_TRANSIT
> parcel.advance(); // IN_TRANSIT -> DELIVERED
> ```

---

## 2. Strategy

> **Roles**: `@StrategyPattern.Context` · `@StrategyPattern.Strategy` · `@StrategyPattern.ConcreteStrategy` · `@StrategyPattern.StrategyField`

```java
package com.acme.patterns.strategy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import org.jpatterns.gof.StrategyPattern;

/*
 * ENUNCIADO:
 * Un calculador de costes de envío (`ShippingCostCalculator`) debe permitir intercambiar en tiempo
 * de ejecución la política de tarifas según el método elegido por el cliente:
 * - Envío estándar (`StandardShippingStrategy`): 4.50 EUR fijos + 0.80 EUR por kg.
 * - Envío exprés (`ExpressShippingStrategy`): 9.90 EUR fijos + 1.75 EUR por kg.
 * - Envío gratuito para pedidos VIP (`FreeVipShippingStrategy`): 0.00 EUR siempre.
 * Aplique el patrón Strategy anotando contexto, campo estrategia, interfaz estrategia y estrategias
 * concretas con `org.jpatterns.gof.StrategyPattern`.
 */

@StrategyPattern.Strategy
public interface ShippingStrategy {
    BigDecimal calculate(double weightKg, BigDecimal orderSubtotal);
}

@StrategyPattern.ConcreteStrategy
public class StandardShippingStrategy implements ShippingStrategy {

    private static final BigDecimal BASE_FEE = new BigDecimal("4.50");
    private static final BigDecimal PER_KG = new BigDecimal("0.80");

    @Override
    public BigDecimal calculate(double weightKg, BigDecimal orderSubtotal) {
        return BASE_FEE.add(PER_KG.multiply(BigDecimal.valueOf(weightKg)))
                .setScale(2, RoundingMode.HALF_UP);
    }
}

@StrategyPattern.ConcreteStrategy
public class ExpressShippingStrategy implements ShippingStrategy {

    private static final BigDecimal BASE_FEE = new BigDecimal("9.90");
    private static final BigDecimal PER_KG = new BigDecimal("1.75");

    @Override
    public BigDecimal calculate(double weightKg, BigDecimal orderSubtotal) {
        return BASE_FEE.add(PER_KG.multiply(BigDecimal.valueOf(weightKg)))
                .setScale(2, RoundingMode.HALF_UP);
    }
}

@StrategyPattern.ConcreteStrategy
public class FreeVipShippingStrategy implements ShippingStrategy {

    @Override
    public BigDecimal calculate(double weightKg, BigDecimal orderSubtotal) {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}

@StrategyPattern.Context
public class ShippingCostCalculator {

    @StrategyPattern.StrategyField
    private ShippingStrategy strategy;

    public ShippingCostCalculator(ShippingStrategy strategy) {
        this.strategy = Objects.requireNonNull(strategy, "strategy must not be null");
    }

    public void setStrategy(ShippingStrategy strategy) {
        this.strategy = Objects.requireNonNull(strategy, "strategy must not be null");
    }

    public BigDecimal computeTotal(double weightKg, BigDecimal orderSubtotal) {
        if (weightKg < 0) {
            throw new IllegalArgumentException("weightKg must be >= 0");
        }
        return orderSubtotal.add(strategy.calculate(weightKg, orderSubtotal));
    }
}
```

> **Uso rápido**:
> ```java
> ShippingCostCalculator calc = new ShippingCostCalculator(new StandardShippingStrategy());
> BigDecimal standardTotal = calc.computeTotal(3.0, new BigDecimal("50.00"));
> calc.setStrategy(new ExpressShippingStrategy());
> BigDecimal expressTotal = calc.computeTotal(3.0, new BigDecimal("50.00"));
> ```

---

## 3. Builder

> **Roles**: `@BuilderPattern.Director` · `@BuilderPattern.Builder` · `@BuilderPattern.ConcreteBuilder` · `@BuilderPattern.Product`

```java
package com.acme.patterns.builder;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jpatterns.gof.BuilderPattern;

/*
 * ENUNCIADO:
 * Un sistema de infraestructura debe construir planes de despliegue de servidores (`ServerProfile`)
 * compuestos por CPU, RAM, disco, sistema operativo y lista de puertos abiertos. Se requiere:
 * - Separar los pasos de construcción mediante una interfaz `ServerProfileBuilder` y un constructor
 *   concreto `CloudServerProfileBuilder` que permita resetear y reutilizar el builder.
 * - Proveer un `ServerProvisioningDirector` capaz de ensamblar perfiles estándar ("Web Node" y
 *   "Database Node") ejecutando los pasos del builder.
 * Aplique el patrón Builder anotando todos sus roles con `org.jpatterns.gof.BuilderPattern`.
 */

@BuilderPattern.Product
public final class ServerProfile {

    private final String hostname;
    private final int cpuCores;
    private final int ramGb;
    private final int diskGb;
    private final String osImage;
    private final List<Integer> openPorts;

    public ServerProfile(
            String hostname,
            int cpuCores,
            int ramGb,
            int diskGb,
            String osImage,
            List<Integer> openPorts) {
        this.hostname = Objects.requireNonNull(hostname, "hostname must not be null");
        this.cpuCores = cpuCores;
        this.ramGb = ramGb;
        this.diskGb = diskGb;
        this.osImage = Objects.requireNonNull(osImage, "osImage must not be null");
        this.openPorts = List.copyOf(openPorts);
    }

    public String getHostname() { return hostname; }
    public int getCpuCores() { return cpuCores; }
    public int getRamGb() { return ramGb; }
    public int getDiskGb() { return diskGb; }
    public String getOsImage() { return osImage; }
    public List<Integer> getOpenPorts() { return openPorts; }
}

@BuilderPattern.Builder
public interface ServerProfileBuilder {
    ServerProfileBuilder reset();
    ServerProfileBuilder hostname(String hostname);
    ServerProfileBuilder compute(int cpuCores, int ramGb);
    ServerProfileBuilder storage(int diskGb);
    ServerProfileBuilder osImage(String osImage);
    ServerProfileBuilder openPort(int port);
    ServerProfile build();
}

@BuilderPattern.ConcreteBuilder
public class CloudServerProfileBuilder implements ServerProfileBuilder {

    private String hostname;
    private int cpuCores;
    private int ramGb;
    private int diskGb;
    private String osImage;
    private List<Integer> openPorts;

    public CloudServerProfileBuilder() {
        reset();
    }

    @Override
    public ServerProfileBuilder reset() {
        this.hostname = "unnamed-node";
        this.cpuCores = 1;
        this.ramGb = 2;
        this.diskGb = 20;
        this.osImage = "ubuntu-24.04-lts";
        this.openPorts = new ArrayList<>();
        return this;
    }

    @Override
    public ServerProfileBuilder hostname(String hostname) {
        this.hostname = hostname;
        return this;
    }

    @Override
    public ServerProfileBuilder compute(int cpuCores, int ramGb) {
        this.cpuCores = cpuCores;
        this.ramGb = ramGb;
        return this;
    }

    @Override
    public ServerProfileBuilder storage(int diskGb) {
        this.diskGb = diskGb;
        return this;
    }

    @Override
    public ServerProfileBuilder osImage(String osImage) {
        this.osImage = osImage;
        return this;
    }

    @Override
    public ServerProfileBuilder openPort(int port) {
        this.openPorts.add(port);
        return this;
    }

    @Override
    public ServerProfile build() {
        if (cpuCores <= 0 || ramGb <= 0 || diskGb <= 0) {
            throw new IllegalStateException("CPU, RAM and disk must be positive");
        }
        return new ServerProfile(hostname, cpuCores, ramGb, diskGb, osImage, openPorts);
    }
}

@BuilderPattern.Director
public class ServerProvisioningDirector {

    public ServerProfile buildWebNode(ServerProfileBuilder builder, String hostname) {
        return builder.reset()
                .hostname(hostname)
                .compute(4, 8)
                .storage(100)
                .osImage("ubuntu-24.04-lts")
                .openPort(80)
                .openPort(443)
                .build();
    }

    public ServerProfile buildDatabaseNode(ServerProfileBuilder builder, String hostname) {
        return builder.reset()
                .hostname(hostname)
                .compute(16, 64)
                .storage(2000)
                .osImage("debian-12-hardened")
                .openPort(5432)
                .build();
    }
}
```

> **Uso rápido**:
> ```java
> ServerProvisioningDirector director = new ServerProvisioningDirector();
> ServerProfileBuilder builder = new CloudServerProfileBuilder();
> ServerProfile db = director.buildDatabaseNode(builder, "pg-primary-01");
> ```

---

## 4. Prototype

> **Roles**: `@PrototypePattern.Prototype` · `@PrototypePattern.ConcretePrototype` · `@PrototypePattern.Operation`
>
> **Trampa de examen**: haz siempre **copia profunda** (*deep copy*) de listas, mapas u objetos mutables internos (`new ArrayList<>(this.tags)`, clonar objetos anidados), de modo que modificar el clon **NO** altere al prototipo original.

```java
package com.acme.patterns.prototype;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.jpatterns.gof.PrototypePattern;

/*
 * ENUNCIADO:
 * Una herramienta de diseño de exámenes permite crear plantillas de cuestionarios (`ExamTemplate`)
 * con título, duración en minutos y lista de secciones (`List<String>`). Los profesores deben poder
 * duplicar cualquier plantilla existente para adaptarla a otro grupo sin modificar la plantilla
 * original (copia profunda de sus secciones).
 * Implemente el patrón Prototype con su interfaz prototipo, prototipo concreto y operación de
 * clonación anotados con `org.jpatterns.gof.PrototypePattern`.
 */

@PrototypePattern.Prototype
public interface DocumentPrototype<T extends DocumentPrototype<T>> {

    @PrototypePattern.Operation
    T copy();
}

@PrototypePattern.ConcretePrototype
public class ExamTemplate implements DocumentPrototype<ExamTemplate> {

    private String title;
    private int durationMinutes;
    private final List<String> sections;

    public ExamTemplate(String title, int durationMinutes, List<String> sections) {
        this.title = Objects.requireNonNull(title, "title must not be null");
        this.durationMinutes = durationMinutes;
        this.sections = new ArrayList<>(Objects.requireNonNull(sections, "sections must not be null"));
    }

    // Constructor de copia: garantiza copia profunda de atributos mutables
    private ExamTemplate(ExamTemplate source) {
        this.title = source.title;
        this.durationMinutes = source.durationMinutes;
        this.sections = new ArrayList<>(source.sections);
    }

    @Override
    @PrototypePattern.Operation
    public ExamTemplate copy() {
        return new ExamTemplate(this);
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = Objects.requireNonNull(title); }
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
    public void addSection(String section) { this.sections.add(Objects.requireNonNull(section)); }
    public List<String> getSections() { return Collections.unmodifiableList(sections); }
}
```

> **Uso rápido**:
> ```java
> ExamTemplate base = new ExamTemplate("Control Check 2", 90, List.of("JPQL", "GoF"));
> ExamTemplate groupB = base.copy();
> groupB.setTitle("Control Check 2 - Grupo B");
> groupB.addSection("React"); // NO modifica base.getSections()
> ```

---

## 5. Command

> **Roles**: `@CommandPattern.Command` · `@CommandPattern.ConcreteCommand` · `@CommandPattern.Invoker` · `@CommandPattern.Receiver`

```java
package com.acme.patterns.command;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import org.jpatterns.gof.CommandPattern;

/*
 * ENUNCIADO:
 * Un controlador de domótica (`SmartHomeHub`) ejecuta acciones sobre un termostato inteligente
 * (`Thermostat`, receptor) encapsulándolas como órdenes reversibles:
 * - `SetTemperatureCommand`: cambia la temperatura objetivo recordando la temperatura previa para
 *   poder restaurarla con `undo()`.
 * - `ToggleEcoModeCommand`: activa o desactiva el modo ahorro y permite deshacer el cambio.
 * El concentrador (`SmartHomeHub`, invocador) debe ejecutar comandos, mantener una pila de historial
 * y ofrecer `undoLast()` para revertir la última operación ejecutada.
 * Aplique el patrón Command anotando todos sus participantes con `org.jpatterns.gof.CommandPattern`.
 */

@CommandPattern.Command
public interface HomeCommand {
    void execute();
    void undo();
}

@CommandPattern.Receiver
public class Thermostat {

    private int targetCelsius;
    private boolean ecoMode;

    public Thermostat(int initialCelsius) {
        this.targetCelsius = initialCelsius;
        this.ecoMode = false;
    }

    public int getTargetCelsius() { return targetCelsius; }
    public void setTargetCelsius(int targetCelsius) { this.targetCelsius = targetCelsius; }
    public boolean isEcoMode() { return ecoMode; }
    public void setEcoMode(boolean ecoMode) { this.ecoMode = ecoMode; }
}

@CommandPattern.ConcreteCommand
public class SetTemperatureCommand implements HomeCommand {

    private final Thermostat thermostat;
    private final int newTemperature;
    private Integer previousTemperature;

    public SetTemperatureCommand(Thermostat thermostat, int newTemperature) {
        this.thermostat = Objects.requireNonNull(thermostat, "thermostat must not be null");
        this.newTemperature = newTemperature;
    }

    @Override
    public void execute() {
        this.previousTemperature = thermostat.getTargetCelsius();
        thermostat.setTargetCelsius(newTemperature);
    }

    @Override
    public void undo() {
        if (previousTemperature != null) {
            thermostat.setTargetCelsius(previousTemperature);
        }
    }
}

@CommandPattern.ConcreteCommand
public class ToggleEcoModeCommand implements HomeCommand {

    private final Thermostat thermostat;
    private Boolean previousEcoMode;

    public ToggleEcoModeCommand(Thermostat thermostat) {
        this.thermostat = Objects.requireNonNull(thermostat, "thermostat must not be null");
    }

    @Override
    public void execute() {
        this.previousEcoMode = thermostat.isEcoMode();
        thermostat.setEcoMode(!previousEcoMode);
    }

    @Override
    public void undo() {
        if (previousEcoMode != null) {
            thermostat.setEcoMode(previousEcoMode);
        }
    }
}

@CommandPattern.Invoker
public class SmartHomeHub {

    private final Deque<HomeCommand> history = new ArrayDeque<>();

    public void run(HomeCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        command.execute();
        history.push(command);
    }

    public boolean undoLast() {
        if (history.isEmpty()) {
            return false;
        }
        history.pop().undo();
        return true;
    }

    public int historySize() {
        return history.size();
    }
}
```

> **Uso rápido**:
> ```java
> Thermostat thermostat = new Thermostat(20);
> SmartHomeHub hub = new SmartHomeHub();
> hub.run(new SetTemperatureCommand(thermostat, 23)); // 23 °C
> hub.run(new ToggleEcoModeCommand(thermostat));      // eco = true
> hub.undoLast();                                     // eco = false
> hub.undoLast();                                     // 20 °C
> ```

---

## 6. Decorator

> **Roles**: `@DecoratorPattern.Component` · `@DecoratorPattern.ConcreteComponent` · `@DecoratorPattern.Decorator` · `@DecoratorPattern.ConcreteDecorator`

```java
package com.acme.patterns.decorator;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;
import org.jpatterns.gof.DecoratorPattern;

/*
 * ENUNCIADO:
 * Un sistema de formateo de mensajes de auditoría (`MessageFormatter`) parte de un formateador base
 * (`PlainMessageFormatter`) que devuelve el mensaje original. Se necesita poder combinar dinámicamente
 * y en cualquier orden distintas capas adicionales sin crear subclases por cada combinación:
 * - `PrefixDecorator`: antepone un prefijo de severidad (ej. "[AUDIT] ").
 * - `Base64Decorator`: codifica en Base64 el resultado producido por el componente envuelto.
 * Implemente el patrón Decorator anotando todos sus participantes con `org.jpatterns.gof.DecoratorPattern`.
 */

@DecoratorPattern.Component
public interface MessageFormatter {
    String format(String message);
}

@DecoratorPattern.ConcreteComponent
public class PlainMessageFormatter implements MessageFormatter {

    @Override
    public String format(String message) {
        return Objects.requireNonNull(message, "message must not be null");
    }
}

@DecoratorPattern.Decorator
public abstract class MessageFormatterDecorator implements MessageFormatter {

    protected final MessageFormatter wrapped;

    protected MessageFormatterDecorator(MessageFormatter wrapped) {
        this.wrapped = Objects.requireNonNull(wrapped, "wrapped must not be null");
    }

    @Override
    public String format(String message) {
        return wrapped.format(message);
    }
}

@DecoratorPattern.ConcreteDecorator
public class PrefixDecorator extends MessageFormatterDecorator {

    private final String prefix;

    public PrefixDecorator(MessageFormatter wrapped, String prefix) {
        super(wrapped);
        this.prefix = Objects.requireNonNull(prefix, "prefix must not be null");
    }

    @Override
    public String format(String message) {
        return prefix + super.format(message);
    }
}

@DecoratorPattern.ConcreteDecorator
public class Base64Decorator extends MessageFormatterDecorator {

    public Base64Decorator(MessageFormatter wrapped) {
        super(wrapped);
    }

    @Override
    public String format(String message) {
        String formatted = super.format(message);
        return Base64.getEncoder().encodeToString(formatted.getBytes(StandardCharsets.UTF_8));
    }
}
```

> **Uso rápido**:
> ```java
> MessageFormatter pipeline = new Base64Decorator(
>         new PrefixDecorator(new PlainMessageFormatter(), "[AUDIT] "));
> String output = pipeline.format("user.login");
> ```

---

## 7. Composite

> **Roles**: `@CompositePattern.Component` · `@CompositePattern.Leaf` · `@CompositePattern.Composite`

```java
package com.acme.patterns.composite;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.jpatterns.gof.CompositePattern;

/*
 * ENUNCIADO:
 * Un módulo de presupuestos representa partidas individuales (`LineItem`, hoja con precio unitario y
 * cantidad) y capítulos compuestos (`BudgetChapter`, que pueden contener tanto partidas individuales
 * como subcapítulos anidados a cualquier profundidad).
 * El cliente debe poder calcular `totalCost()` y `itemCount()` de forma uniforme tanto sobre una
 * partida individual como sobre un capítulo completo.
 * Aplique el patrón Composite anotando todos los roles con `org.jpatterns.gof.CompositePattern`.
 */

@CompositePattern.Component
public interface BudgetNode {
    String getName();
    BigDecimal totalCost();
    int itemCount();
}

@CompositePattern.Leaf
public class LineItem implements BudgetNode {

    private final String name;
    private final BigDecimal unitPrice;
    private final int quantity;

    public LineItem(String name, BigDecimal unitPrice, int quantity) {
        this.name = Objects.requireNonNull(name, "name must not be null");
        this.unitPrice = Objects.requireNonNull(unitPrice, "unitPrice must not be null");
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity must be >= 0");
        }
        this.quantity = quantity;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public BigDecimal totalCost() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    @Override
    public int itemCount() {
        return quantity;
    }
}

@CompositePattern.Composite
public class BudgetChapter implements BudgetNode {

    private final String name;
    private final List<BudgetNode> children = new ArrayList<>();

    public BudgetChapter(String name) {
        this.name = Objects.requireNonNull(name, "name must not be null");
    }

    public void add(BudgetNode node) {
        children.add(Objects.requireNonNull(node, "node must not be null"));
    }

    public void remove(BudgetNode node) {
        children.remove(node);
    }

    public List<BudgetNode> getChildren() {
        return Collections.unmodifiableList(children);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public BigDecimal totalCost() {
        return children.stream()
                .map(BudgetNode::totalCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public int itemCount() {
        return children.stream()
                .mapToInt(BudgetNode::itemCount)
                .sum();
    }
}
```

> **Uso rápido**:
> ```java
> BudgetChapter hardware = new BudgetChapter("Hardware");
> hardware.add(new LineItem("Monitor", new BigDecimal("250.00"), 2));
> BudgetChapter project = new BudgetChapter("Proyecto Total");
> project.add(hardware);
> project.add(new LineItem("Licencia IDE", new BigDecimal("120.00"), 1));
> BigDecimal total = project.totalCost(); // 620.00
> ```

---

## 8. Flyweight

> **Roles**: `@FlyweightPattern.Flyweight` · `@FlyweightPattern.ConcreteFlyweight` · `@FlyweightPattern.FlyweightFactory`
>
> **Reglas clave de examen**:
> 1. **Estado intrínseco** (compartido): `final` e inmutable dentro del `ConcreteFlyweight` (aquí `iconName`, `colorHex`, `svgPayload`).
> 2. **Estado extrínseco** (variable): **nunca** se guarda como atributo del flyweight; se pasa como parámetro al método (`render(double lat, double lon, String label)`).
> 3. **Caché thread-safe**: `ConcurrentHashMap` + `computeIfAbsent` en la `FlyweightFactory` para garantizar que dos peticiones con la misma clave devuelven **exactamente la misma referencia (`==`)**.

```java
package com.acme.patterns.flyweight;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.jpatterns.gof.FlyweightPattern;

/*
 * ENUNCIADO:
 * Un visor cartográfico necesita renderizar 100.000 marcadores en un mapa, pero solo existen unas
 * pocas decenas de estilos visuales (combinación de nombre de icono, color hexadecimal y código SVG).
 * Para evitar agotar la memoria, separe:
 * - Estado intrínseco inmutable compartido en `ConcreteMarkerStyle` (`iconName`, `colorHex`, `svgPayload`).
 * - Estado extrínseco variable (`latitude`, `longitude`, `label`) pasado en cada llamada a `render(...)`.
 * Gestione la reutilización de instancias mediante `MarkerStyleFactory` usando `ConcurrentHashMap`
 * de forma que solicitudes con la misma clave compartan exactamente la misma instancia.
 * Anote los participantes con `org.jpatterns.gof.FlyweightPattern`.
 */

@FlyweightPattern.Flyweight
public interface MarkerStyle {
    String getIconName();
    String getColorHex();
    String render(double latitude, double longitude, String label);
}

@FlyweightPattern.ConcreteFlyweight
public final class ConcreteMarkerStyle implements MarkerStyle {

    private final String iconName;
    private final String colorHex;
    private final String svgPayload;

    ConcreteMarkerStyle(String iconName, String colorHex, String svgPayload) {
        this.iconName = Objects.requireNonNull(iconName, "iconName must not be null");
        this.colorHex = Objects.requireNonNull(colorHex, "colorHex must not be null");
        this.svgPayload = Objects.requireNonNull(svgPayload, "svgPayload must not be null");
    }

    @Override
    public String getIconName() {
        return iconName;
    }

    @Override
    public String getColorHex() {
        return colorHex;
    }

    @Override
    public String render(double latitude, double longitude, String label) {
        return String.format(
                "[%s|%s] %s @ (%.4f, %.4f) %s",
                iconName, colorHex, label, latitude, longitude, svgPayload);
    }
}

@FlyweightPattern.FlyweightFactory
public class MarkerStyleFactory {

    private final ConcurrentMap<String, MarkerStyle> pool = new ConcurrentHashMap<>();

    public MarkerStyle getStyle(String iconName, String colorHex, String svgPayload) {
        Objects.requireNonNull(iconName, "iconName must not be null");
        Objects.requireNonNull(colorHex, "colorHex must not be null");
        Objects.requireNonNull(svgPayload, "svgPayload must not be null");

        String key = iconName + "|" + colorHex;
        return pool.computeIfAbsent(key, k -> new ConcreteMarkerStyle(iconName, colorHex, svgPayload));
    }

    public int cachedStylesCount() {
        return pool.size();
    }
}
```

> **Uso rápido**:
> ```java
> MarkerStyleFactory factory = new MarkerStyleFactory();
> MarkerStyle s1 = factory.getStyle("hospital", "#E53935", "<svg>H</svg>");
> MarkerStyle s2 = factory.getStyle("hospital", "#E53935", "<svg>H</svg>");
> // s1 == s2 es true y factory.cachedStylesCount() == 1
> String pinA = s1.render(37.3891, -5.9845, "Virgen del Rocío");
> String pinB = s2.render(37.4020, -5.9912, "Macarena");
> ```

---

## 9. Proxy

> **Roles**: `@ProxyPattern.Subject` · `@ProxyPattern.RealSubject` · `@ProxyPattern.Proxy`
>
> **Tipos de Proxy típicos en examen** (`ProxyPattern.Variation` opcional en `@ProxyPattern.Proxy`):
> - **Virtual Proxy**: retarda la instanciación costosa del `RealSubject` hasta el primer uso (*lazy loading*).
> - **Protection Proxy**: comprueba permisos/roles antes de delegar en el `RealSubject`.
> - **Caching / Smart Reference Proxy**: cachea respuestas o registra accesos/auditoría alrededor de la llamada real.

```java
package com.acme.patterns.proxy;

import java.util.Objects;
import org.jpatterns.gof.ProxyPattern;

/*
 * ENUNCIADO:
 * Un repositorio de informes financieros confidenciales (`ReportLoader`) carga ficheros pesados desde
 * almacenamiento remoto mediante `RealReportLoader` (cuya construcción y lectura son costosas).
 * Se pide interponer un proxy (`SecuredLazyReportProxy`) que implemente la misma interfaz y:
 * 1. Controle el acceso (Protection Proxy): solo los usuarios con rol `"FINANCE_ADMIN"` pueden leer
 *    el informe; cualquier otro rol debe provocar una `SecurityException`.
 * 2. Retrase la instanciación de `RealReportLoader` hasta la primera llamada autorizada (Virtual Proxy)
 *    y reutilice el contenido ya cargado en lecturas posteriores (caché en memoria).
 * Aplique el patrón Proxy anotando todos sus participantes con `org.jpatterns.gof.ProxyPattern`.
 */

@ProxyPattern.Subject
public interface ReportLoader {
    String loadContent(String requesterRole);
}

@ProxyPattern.RealSubject
public class RealReportLoader implements ReportLoader {

    private final String reportId;
    private final String rawPayload;

    public RealReportLoader(String reportId) {
        this.reportId = Objects.requireNonNull(reportId, "reportId must not be null");
        this.rawPayload = fetchExpensiveRemoteReport(this.reportId);
    }

    private String fetchExpensiveRemoteReport(String id) {
        return "CONFIDENTIAL_REPORT[" + id + "]: revenue=1_450_000_EUR";
    }

    @Override
    public String loadContent(String requesterRole) {
        return rawPayload;
    }

    public String getReportId() {
        return reportId;
    }
}

@ProxyPattern.Proxy
public class SecuredLazyReportProxy implements ReportLoader {

    private static final String ALLOWED_ROLE = "FINANCE_ADMIN";

    private final String reportId;
    private RealReportLoader realLoader;
    private String cachedContent;

    public SecuredLazyReportProxy(String reportId) {
        this.reportId = Objects.requireNonNull(reportId, "reportId must not be null");
    }

    @Override
    public String loadContent(String requesterRole) {
        if (!ALLOWED_ROLE.equals(requesterRole)) {
            throw new SecurityException("Access denied for role: " + requesterRole);
        }
        if (cachedContent == null) {
            if (realLoader == null) {
                realLoader = new RealReportLoader(reportId);
            }
            cachedContent = realLoader.loadContent(requesterRole);
        }
        return cachedContent;
    }

    public boolean isRealSubjectInitialized() {
        return realLoader != null;
    }
}
```

> **Uso rápido**:
> ```java
> ReportLoader report = new SecuredLazyReportProxy("Q4-2026");
> // Aquí todavía NO se ha instanciado RealReportLoader
> String content = report.loadContent("FINANCE_ADMIN"); // Carga perezosa + caché
> // report.loadContent("GUEST"); -> lanza SecurityException
> ```

---

## 10. Model-View-Controller (MVC)

> **Importante sobre `jpatterns:0.0.1`**: `Model-View-Controller` es un patrón **arquitectónico / compuesto** (no pertenece a los 23 patrones del paquete `org.jpatterns.gof.*`, por lo que `org.jpatterns:jpatterns:0.0.1` no incluye una anotación `@ModelViewControllerPattern`).
> - En **Java clásico**, el acoplamiento limpio entre **Model** y **View** se implementa mediante **Observer** (`@ObserverPattern.Subject` en el `Model`, `@ObserverPattern.Observer` / `@ObserverPattern.ConcreteObserver` en la `View`, que **sí existen** en `org.jpatterns.gof.ObserverPattern`), mientras el **Controller** recibe acciones del usuario y actualiza el `Model`.
> - En **Spring Boot + React**: **Model** = `@Entity` + `@Repository` + `@Service`; **Controller** = `@RestController` / `@Controller`; **View** = componentes React (o plantillas Thymeleaf).

```java
package com.acme.patterns.mvc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.jpatterns.gof.ObserverPattern;

/*
 * ENUNCIADO:
 * Implemente una arquitectura Model-View-Controller (MVC) para un carrito de compra:
 * - Model (`CartModel`): mantiene los productos y calcula el importe total, validando que el precio
 *   no sea negativo y notificando automáticamente a todas las vistas suscritas cuando cambia su estado
 *   (desacoplado mediante el patrón Observer).
 * - View (`CartView` y `SummaryCartView`): presenta el estado actual del carrito (`onModelChanged(...)`) sin
 *   contener lógica de negocio ni modificar directamente el modelo.
 * - Controller (`CartController`): recibe las acciones del usuario (`handleAddItem`, `handleClearCart`), valida
 *   la entrada y delega las modificaciones en `CartModel` (lo que dispara la actualización de las vistas).
 */

public record CartLine(String productName, BigDecimal unitPrice, int quantity) {

    public CartLine {
        Objects.requireNonNull(productName, "productName must not be null");
        Objects.requireNonNull(unitPrice, "unitPrice must not be null");
        if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("unitPrice must be >= 0");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be > 0");
        }
    }

    public BigDecimal subtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}

// VIEW (interfaz observadora del modelo)
@ObserverPattern.Observer
public interface CartView {
    void onModelChanged(List<CartLine> lines, BigDecimal total);
}

// MODEL (datos, reglas de negocio y notificación a vistas)
@ObserverPattern.Subject
public class CartModel {

    private final List<CartLine> lines = new ArrayList<>();
    private final List<CartView> views = new ArrayList<>();

    public void attachView(CartView view) {
        views.add(Objects.requireNonNull(view, "view must not be null"));
    }

    public void detachView(CartView view) {
        views.remove(view);
    }

    public void addLine(CartLine line) {
        lines.add(Objects.requireNonNull(line, "line must not be null"));
        notifyViews();
    }

    public void clear() {
        lines.clear();
        notifyViews();
    }

    public List<CartLine> getLines() {
        return Collections.unmodifiableList(lines);
    }

    public BigDecimal getTotal() {
        return lines.stream()
                .map(CartLine::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void notifyViews() {
        List<CartLine> snapshot = getLines();
        BigDecimal total = getTotal();
        for (CartView view : views) {
            view.onModelChanged(snapshot, total);
        }
    }
}

// CONCRETE VIEW (presentación pura, sin lógica de negocio)
@ObserverPattern.ConcreteObserver
public class SummaryCartView implements CartView {

    private String lastRenderedOutput = "Cart(0 items, total=0)";

    @Override
    public void onModelChanged(List<CartLine> lines, BigDecimal total) {
        int totalUnits = lines.stream().mapToInt(CartLine::quantity).sum();
        this.lastRenderedOutput = String.format("Cart(%d items, total=%s EUR)", totalUnits, total);
    }

    public String getLastRenderedOutput() {
        return lastRenderedOutput;
    }
}

// CONTROLLER (recibe eventos de entrada y coordina cambios sobre el modelo)
public class CartController {

    private final CartModel model;

    public CartController(CartModel model) {
        this.model = Objects.requireNonNull(model, "model must not be null");
    }

    public void handleAddItem(String productName, BigDecimal unitPrice, int quantity) {
        if (productName == null || productName.isBlank()) {
            throw new IllegalArgumentException("productName must not be blank");
        }
        model.addLine(new CartLine(productName.trim(), unitPrice, quantity));
    }

    public void handleClearCart() {
        model.clear();
    }
}
```

> **Uso rápido**:
> ```java
> CartModel model = new CartModel();
> SummaryCartView view = new SummaryCartView();
> model.attachView(view);
> CartController controller = new CartController(model);
> controller.handleAddItem("Teclado mecánico", new BigDecimal("79.90"), 2);
> // view.getLastRenderedOutput() -> "Cart(2 items, total=159.80 EUR)"
> ```

---

## Checklist rápido de examen (Patrones GoF + `jpatterns`)

- [ ] **Imports correctos**: `org.jpatterns.gof.<NombrePattern>` (no mezclar con clases de dominio con el mismo nombre).
- [ ] **Todos los roles anotados**: revisa el enunciado y comprueba que ninguna clase, interfaz, campo (`@StrategyPattern.StrategyField`) o método (`@PrototypePattern.Operation`) se haya quedado sin su anotación.
- [ ] **Una clase pública por archivo `.java`**: en tu proyecto real separa cada `public interface` / `public class` en su propio archivo dentro del paquete pedido por el enunciado (en estas plantillas se muestran juntas por legibilidad para copiar).
- [ ] **State**: ningún `if`/`switch` sobre estados en el `Context`; las transiciones viven en los `ConcreteState`.
- [ ] **Strategy**: el `Context` delega en el campo anotado con `@StrategyPattern.StrategyField` y permite cambiarlo o inyectarlo por constructor.
- [ ] **Prototype**: los atributos mutables (`List`, `Map`, objetos anidados) se clonan en profundidad (`new ArrayList<>(source.list)`).
- [ ] **Decorator**: la clase abstracta `Decorator` **implementa `Component` Y tiene un atributo `Component`** (composición + herencia de interfaz).
- [ ] **Composite**: el `Composite` **implementa `Component` Y almacena `List<Component>`** delegando recursivamente.
- [ ] **Flyweight**: estado intrínseco `final`/inmutable; estado extrínseco pasado por parámetro; `ConcurrentHashMap.computeIfAbsent` en la `FlyweightFactory` (y testea con `assertSame(a, b)`).
- [ ] **Proxy**: implementa la misma interfaz `Subject` que `RealSubject`, intercepta el acceso (permisos, carga perezosa, caché) y solo instancia/invoca al `RealSubject` cuando corresponde.
- [ ] **MVC**: el `Model` no importa ni conoce implementaciones concretas de `View` (notifica por interfaz Observer); la `View` solo pinta; el `Controller` traduce entradas en llamadas al `Model`.
