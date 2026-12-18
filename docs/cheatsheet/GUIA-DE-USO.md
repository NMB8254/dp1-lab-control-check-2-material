# Guía de uso del Kit de Supervivencia (DP1)

Esta carpeta reúne **5 archivos** pensados para ir directo al grano en el examen práctico. No hace falta sabérselos de memoria: la idea es leer el enunciado, abrir el archivo que toca, copiar el bloque adecuado y adaptarlo a los nombres de tu proyecto.

---

## Mapa rápido: ¿qué archivo abro según lo que me pidan?

| Si el enunciado te pide... | Abre este archivo |
| :--- | :--- |
| Hacer una consulta a la base de datos en un `Repository` (`@Query`, filtros, `JOIN`, `GROUP BY`, subconsultas, paginación...) | [`jpql-recipes.md`](./jpql-recipes.md) |
| Refactorizar código aplicando un patrón de diseño GoF (State, Strategy, Builder, Decorator, Proxy, etc.) y anotarlo con `jpatterns` | [`jpatterns-templates.md`](./jpatterns-templates.md) |
| Escribir tests unitarios de un servicio con JUnit 5 y Mockito (casos buenos, errores, valores límite, bucles...) | [`junit-patterns.java`](./junit-patterns.java) |
| Crear endpoints REST (`GET`, `POST`, `PUT`, `DELETE`) y probarlos con `@WebMvcTest` y `MockMvc` | [`rest-controller-template.java`](./rest-controller-template.java) |
| Montar una pantalla o componente en React (pedir datos al backend, pintar listas, formularios y tests) | [`react-component-template.jsx`](./react-component-template.jsx) |

---

## 1. [`jpql-recipes.md`](./jpql-recipes.md) — Consultas a base de datos (JPQL y `@Query`)

### ¿En qué consiste y qué incluye?
Es un recetario de consultas para repositorios de Spring Data JPA. En lugar de pelear desde cero con la sintaxis de JPQL, aquí tienes ejemplos listos para copiar ordenados por tipo de problema:

- **Filtros y ordenación**: filtrar por varios campos, rangos de fechas, búsquedas de texto sin distinguir mayúsculas y filtros opcionales (cuando un parámetro puede venir `null`).
- **Relaciones entre entidades (`JOIN` y `LEFT JOIN FETCH`)**: unir tablas relacionadas y traer datos de golpe para evitar consultas repetidas.
- **Colecciones**: comprobar si una lista está vacía, cuántos elementos tiene o si contiene un valor.
- **Cálculos por grupos**: `COUNT`, `SUM`, `AVG`, `MIN`, `MAX`, `GROUP BY` y `HAVING` (incluido cómo buscar elementos que cumplan *todos* los requisitos de una lista).
- **Subconsultas**: detectar solapes de fechas, comprobar que *todos* los hijos cumplen una regla (`NOT EXISTS`), o comparar contra medias y máximos.
- **Proyecciones, paginación y SQL nativo**: devolver resúmenes (DTOs/`record` o interfaces), paginar resultados con `Pageable` y usar `nativeQuery = true` cuando JPQL no llegue.
- **Checklist final**: lista corta para detectar errores típicos en menos de un minuto si una consulta no arranca.

### Cómo usarlo paso a paso
1. **Abre el mapa rápido del principio del archivo** y busca la frase que más se parezca a tu enunciado (por ejemplo, *"disponible sin solapes"* o *"cuenta por grupo"*).
2. **Ve a esa sección** y lee el comentario `ENUNCIADO` de la receta para confirmar que encaja con lo que te piden.
3. **Copia el método con su `@Query`** y pégalo dentro de tu interfaz `*Repository`.
4. **Cambia los nombres a los de tu proyecto**:
   - Cambia el nombre de la clase entidad (por ejemplo `Flight` → tu entidad).
   - Cambia los atributos (recuerda: en JPQL van los **nombres de los campos de Java**, no los nombres de columnas con guiones bajos de SQL).
   - Ajusta los `@Param("...")` para que coincidan letra por letra con cada `:parametro` dentro del `@Query`.
5. **Comprueba los bordes**: si usas `SUM` o `AVG`, deja el `COALESCE(..., 0)` para evitar `null`; si devuelves un DTO con `SELECT new ...`, asegúrate de poner el paquete completo de tu DTO y que el orden de tipos coincida con su constructor.

---

## 2. [`jpatterns-templates.md`](./jpatterns-templates.md) — Patrones de diseño GoF con `jpatterns`

### ¿En qué consiste y qué incluye?
Es una colección de plantillas completas en Java para los **10 patrones** más habituales en exámenes: **State, Strategy, Builder, Prototype, Command, Decorator, Composite, Flyweight, Proxy y MVC**.

Además del código, trae tres ayudas muy útiles:
- **Dependencia Maven** de `jpatterns` lista para comprobar en el `pom.xml`.
- **Tabla de decisión rápida**: te dice qué patrón elegir según las pistas del enunciado y qué anotaciones (`@StatePattern.Context`, `@StrategyPattern.Strategy`, etc.) lleva cada clase.
- **Comparativas "trampa"**: explica en dos líneas cómo no confundir parejas clásicas como *State vs Strategy*, *Decorator vs Proxy*, *Decorator vs Composite* o *Builder vs Prototype*.

### Cómo usarlo paso a paso
1. **Lee el enunciado e identifica el problema** usando la tabla de decisión rápida al inicio del archivo. Si dudas entre dos patrones parecidos, mira la tabla de comparativas justo debajo.
2. **Salta a la sección del patrón elegido** y revisa el mini-enunciado y los roles que aparecen (por ejemplo, en *Strategy*: `Context`, `Strategy` y `ConcreteStrategy`).
3. **Crea en tu proyecto las clases/interfaces correspondientes** (en el examen suele ser mejor poner cada clase pública en su propio archivo `.java` dentro de su paquete).
4. **Copia la estructura y las anotaciones `@...Pattern.*`** de `org.jpatterns.gof.*` en cada clase/interfaz según el papel que cumple.
5. **Sustituye la lógica del ejemplo por la de tu enunciado** manteniendo la forma en la que se conectan las clases (quién llama a quién y qué interfaz implementan).
6. **Repasa el checklist del final del documento** antes de entregar para asegurarte de que no te falta ninguna anotación de rol ni ningún import.

---

## 3. [`junit-patterns.java`](./junit-patterns.java) — Tests unitarios con JUnit 5 y Mockito

### ¿En qué consiste y qué incluye?
Es una clase de test completa que enseña cómo probar un **servicio** sin necesitar base de datos ni arrancar Spring, simulando sus dependencias (repositorios, clientes externos) con *mocks* (objetos falsos controlados por el test).

Está dividida en 4 bloques bien separados:
1. **Casos felices (cuando todo va bien)**: comprobar varios resultados a la vez con `assertAll`, simular lo que devuelve un repositorio con `when(...).thenReturn(...)` y verificar que se llamó al repositorio con los datos correctos (`verify` y `ArgumentCaptor`).
2. **Casos negativos y excepciones**: comprobar que un método lanza la excepción esperada (`assertThrows`), verificar su mensaje y asegurarse de que **no** se guardó nada en base de datos (`verify(..., never())` o `verifyNoInteractions`).
3. **Tests parametrizados**: probar de golpe muchas combinaciones, rangos/valores frontera (`@CsvSource`), entradas inválidas (`@NullAndEmptySource`, `@ValueSource`) y bucles con 0, 1 y varios elementos (`@MethodSource`).
4. **Manejo de `Optional`**: cómo probar tanto el caso en el que hay resultado (`Optional.of(...)`) como el caso vacío (`Optional.empty()`).

Al final del archivo hay unas clases de soporte para que el ejemplo se entienda entero por sí solo (esas **no** se copian al examen).

### Cómo usarlo paso a paso
1. **Crea tu clase de test** en `src/test/java/.../TuServicioTest.java` y anótala arriba con `@ExtendWith(MockitoExtension.class)`.
2. **Declara tus dependencias y el servicio a probar**:
   - Pon `@Mock` en los repositorios o servicios de los que depende tu clase.
   - Pon `@InjectMocks` en el servicio que vas a testear.
   - Prepara tus datos de prueba reutilizables dentro de `@BeforeEach void setUp()`.
3. **Copia solo los tests del bloque que necesites** (un caso positivo, un `assertThrows`, un `@CsvSource` para rangos, etc.) y sigue siempre el orden **Arrange → Act → Assert**:
   - *Arrange*: prepara datos y define qué devuelven los mocks (`when(...).thenReturn(...)`).
   - *Act*: llama al método real de tu servicio.
   - *Assert*: comprueba el resultado y las llamadas a los mocks (`verify`).
4. **Cuidado con un fallo muy común**: no metas `when(...)` dentro del `@BeforeEach` si no lo usan todos los tests; Mockito en modo estricto dará un `UnnecessaryStubbingException`. Define cada `when(...)` solo en el test que lo necesita.
5. **Ignora la sección final de "Clases de soporte"**: en el examen usarás tus entidades, repositorios y servicios reales.

---

## 4. [`rest-controller-template.java`](./rest-controller-template.java) — Controlador REST y Test `@WebMvcTest`

### ¿En qué consiste y qué incluye?
Tiene **dos bloques** que se complementan (uno para el código principal y otro para su test):

- **Bloque 1 — El Controlador (`@RestController`)**: muestra cómo escribir una API REST limpia bajo `/api/v1/...` con los 4 verbos principales:
  - `GET` de listado con parámetros en la URL (`@RequestParam`) → devuelve `200 OK`.
  - `GET` por identificador en la ruta (`@PathVariable`) → devuelve `200 OK`.
  - `POST` con cuerpo JSON validado (`@RequestBody @Valid`) → devuelve `201 Created` + cabecera `Location`.
  - `PUT` con id + cuerpo validado → devuelve `200 OK`.
  - `DELETE` por id → devuelve `204 No Content` (sin cuerpo).
  - Todo respetando la regla de oro: **el controlador no contiene lógica de negocio**, solo recoge la petición, llama una única vez al servicio y devuelve el `ResponseEntity`.
- **Bloque 2 — El Test web (`@WebMvcTest`)**: prueba únicamente la capa HTTP usando `MockMvc` (simula peticiones HTTP sin levantar servidor real), `ObjectMapper` (convierte objetos Java a JSON) y `@MockitoBean` (simula el servicio). Incluye ejemplos de peticiones válidas (`200`, `201`, `204`) y peticiones **inválidas que fallan `@Valid` (`400 Bad Request`)** comprobando que ni siquiera se llama al servicio.

### Cómo usarlo paso a paso
1. **Para crear el controlador**:
   - Crea `TuRecursoController.java` en `src/main/java/...`.
   - Copia los imports del **Bloque 1** y la clase `LabStationController` (añadiendo `public` delante de `class`).
   - Cambia la ruta `@RequestMapping("/api/v1/...")`, inyecta tu servicio real por constructor y adapta los nombres de métodos y DTOs.
   - Deja solo los endpoints que te pida el enunciado (si solo piden `GET` y `POST`, borra el resto).
2. **Para validar entradas automáticamente**:
   - Mira los `record` del final del archivo como referencia para poner `@NotBlank`, `@NotNull`, `@Min`, `@Max` o `@Size` en tus DTOs de entrada, y no olvides `@Valid` junto a `@RequestBody` en el controlador.
3. **Para crear el test del controlador**:
   - Crea `TuRecursoControllerTest.java` en `src/test/java/...`.
   - Copia los imports del **Bloque 2** y la clase `LabStationControllerTest`.
   - En `@WebMvcTest(controllers = TuRecursoController.class)` pon tu controlador y en `@MockitoBean` pon tu servicio.
   - Copia los tests de los endpoints que hayas creado: al menos uno válido (`200` o `201`) y, si tienes `POST`/`PUT` con `@Valid`, uno con datos inválidos esperando `400` y verificando `verifyNoInteractions`.
4. **Dos ajustes rápidos si algo falla al ejecutar el test**:
   - Si tu proyecto usa **Spring Boot 3.3 o anterior** y no reconoce `@MockitoBean`, cámbialo por `@MockBean`.
   - Si el proyecto tiene **Spring Security** y el test devuelve `401` o `403`, añade `@AutoConfigureMockMvc(addFilters = false)` encima de la clase de test (o usa `@WithMockUser` + `.with(csrf())` si el enunciado pide probar seguridad).

---

## 5. [`react-component-template.jsx`](./react-component-template.jsx) — Componentes React, Hook y Tests

### ¿En qué consiste y qué incluye?
Es una plantilla completa de frontend en React pensada para conectarse a una API REST (de hecho, usa la misma ruta `/api/v1/lab-stations` que la plantilla de backend). Incluye **5 bloques**:

1. **Custom Hook (`useFetchData`)**: encapsula la carga de datos con `fetch`, devolviendo `{ data, loading, error, refetch }` y cancelando la petición si el componente se desmonta.
2. **Componente presentacional puro (`LabStationList`)**: solo recibe `props` y pinta la lista con `.map()` usando una `key` única (`station.id`). No hace `fetch` ni guarda estado propio; cuando el usuario pulsa un botón, avisa al padre mediante funciones recibidas por `props`.
3. **Formulario controlado (`LabStationForm`)**: maneja inputs de texto, número y checkbox guardando sus valores en `useState`, actualizándolos con `onChange`, evitando que la página recargue con `event.preventDefault()` en `onSubmit` y validando antes de enviar.
4. **Componente contenedor (`LabStationsContainer`)**: coordina toda la pantalla. Carga los datos al arrancar (`useEffect` con `async/await` + `fetch`), muestra estados de `loading` y `error`, y aplica *lifting state up* (mantiene arriba el estado compartido —la lista y el elemento seleccionado— y lo reparte hacia abajo a la lista y al formulario).
5. **Tests con React Testing Library + Vitest/Jest**: ejemplos listos con `render`, `screen`, `fireEvent`, `userEvent` y `fetch` simulado para probar la lista, el formulario, la carga inicial, crear un elemento y mostrar un error HTTP.

### Cómo usarlo paso a paso
1. **Decide qué piezas te pide el enunciado** y copia solo los bloques necesarios en sus archivos dentro de `src/`:
   - Bloque 1 → `src/hooks/useFetchData.js` (si te piden un custom hook reutilizable).
   - Bloque 2 → `src/components/TuLista.jsx` (componente solo de vista).
   - Bloque 3 → `src/components/TuFormulario.jsx` (formulario controlado).
   - Bloque 4 → `src/pages/TuContenedor.jsx` (pantalla principal que conecta con el backend).
   - Bloque 5 → `src/pages/TuContenedor.test.jsx` (tests).
2. **Adapta la URL y los campos**: cambia `API_URL` por el endpoint de tu examen y sustituye `code`, `label`, `seatCapacity` y `active` por las propiedades reales del JSON que devuelve tu backend.
3. **Comprueba los detalles que más suelen preguntar**:
   - Que `useEffect` tenga la función `async` **dentro** y nunca `useEffect(async () => ...)`.
   - Que tras `await fetch(...)` siempre compruebes `if (!response.ok)`.
   - Que cada elemento de `.map(...)` tenga `key={item.id}` (nunca el índice del array).
   - Que el `<form>` tenga `onSubmit` con `event.preventDefault()`.
4. **Si tu proyecto usa Jest en vez de Vitest**: borra la línea `import { ... } from "vitest";` y reemplaza `vi` por `jest` en el Bloque 5. El resto del test funciona igual.

---

## Rutina rápida recomendada el día del examen

1. **No copies un archivo entero de golpe**: copia solo el bloque o receta que responde a la tarea actual; así evitas imports sobrantes y errores de compilación innecesarios.
2. **Primero haz que compile, luego pule**: renombra clases, rutas y campos al dominio del examen, ejecuta los tests rápido y verifica que el esqueleto arranca en verde.
3. **Usa los comentarios de cada archivo como mini-guía**: los avisos sobre `COALESCE`, `UnnecessaryStubbingException`, `@MockitoBean` vs `@MockBean`, Spring Security o `response.ok` cubren los bloqueos más frecuentes en un examen con tiempo limitado.
