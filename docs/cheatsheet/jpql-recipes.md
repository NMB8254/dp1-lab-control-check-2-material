# Recetario JPQL y `@Query` — Kit de Supervivencia (Spring Boot 3 / JPA / Hibernate 6)

> **Cómo usar este archivo en el examen**: localiza en la tabla el tipo de enunciado que te han puesto, copia el bloque `@Query` completo y renombra entidades, atributos y parámetros según tu modelo. Todos los ejemplos usan **Spring Boot 3** (`jakarta.persistence.*`), **Java 17+** (text blocks `"""`) y están listos para compilar.

---

## Mapa rápido: "¿Qué me pide el enunciado?"

| Si el enunciado dice... | Patrón que necesitas | Sección |
| :--- | :--- | :--- |
| "filtra por X, Y, ordena por A y en caso de empate por B" | `@Param` + `ORDER BY a ASC, b ASC` | [1. Filtros y `ORDER BY`](#1-parámetros-param-filtros-y-order-by) |
| "si el parámetro es `null`, no filtrar por ese criterio" | `(:p IS NULL OR e.campo = :p)` | [1.3 Filtros opcionales](#13-filtros-opcionales-dinámicos-sin-criteria-y-orden-con-nulos-al-final) |
| "navega por relaciones A → B → C" / "evita el problema N+1" | `JOIN` encadenado / `LEFT JOIN FETCH` | [2. Joins y `FETCH`](#2-inner-join-left-join-joins-encadenados-y-left-join-fetch) |
| "incluye también los que tienen 0 hijos que cumplan X" | `LEFT JOIN e.hijos h ON h.condicion = ...` | [2.2 `LEFT JOIN ... ON`](#22-left-join-con-condición-en-on-la-trampa-del-where) |
| "que no tenga hijos" / "con al menos N elementos" / "que contenga X" | `IS [NOT] EMPTY`, `SIZE()`, `MEMBER OF`, `IN` | [3. Colecciones](#3-colecciones-is-empty-size-member-of-in) |
| "cuenta, suma, media, mínimo, máximo por grupo" / "al menos N" | `GROUP BY` + `HAVING` + `COALESCE` | [4. Agregaciones](#4-agregaciones-count-avg-sum-max-min-group-by-having) |
| "que tenga **TODOS** los tags/habilidades de esta lista" | `IN :lista` + `GROUP BY` + `HAVING COUNT(DISTINCT ...) = :n` | [4.3 División relacional](#43-división-relacional-contiene-todos-los-elementos-de-una-lista) |
| "disponible en intervalo `[from, to)` sin solapes" / "sin incidencias activas" | `NOT EXISTS (SELECT x.id FROM ... WHERE ...)` | [5.1 Solape de intervalos (`NOT EXISTS`)](#51-exclusión-de-solapes-de-intervalos-not-exists) |
| "**TODOS** sus hijos cumplen la condición X" | `NOT EXISTS` hijo que **incumpla** X (+ `EXISTS` si no vale vacío) | [5.2 Cuantificación universal](#52-cuantificación-universal-todos-los-hijos-cumplen-x-not-exists--exists) |
| "mayor que **todos** los de..." / "mayor que **alguno** de..." | `ALL` / `ANY` (`SOME`) | [5.4 `ALL` y `ANY`](#54-subconsultas-con-all-y-any--some) |
| "por encima de la media" / "el registro más reciente de cada entidad" | Subconsulta escalar correlacionada | [5.5 Escalares y máximo por grupo](#55-subconsultas-escalares-y-máximo-por-grupo-correlacionada) |
| "devuelve un DTO / resumen calculado sin cargar la entidad" | `SELECT new paquete.MiRecord(...)` o Interface con `AS` | [6. Proyecciones](#6-proyecciones-java-record-e-interfaces-as-alias) |
| "devuelve resultados paginados" | `Pageable` / `Page<T>` (+ `countQuery`) | [7. Paginación](#7-paginación-pageable-paget-slicet-y-countquery) |
| "usa SQL nativo / `LIMIT` / funciones propias de BD" | `nativeQuery = true` + Interface projection | [8. Consultas nativas](#8-consultas-nativas-nativequery--true) |

---

## Reglas de oro de JPQL (antes de escribir una sola línea)

1. **JPQL habla de Java, NO de SQL**: escribe nombres de **clases `@Entity`** (`Order`, `MedicalShift`) y **atributos Java** (`orderDate`, `doctor.department`), nunca nombres de tablas (`orders`) ni columnas (`order_date`) salvo en `nativeQuery = true`.
2. **Usa text blocks `"""`** (Java 17+): evita el error clásico de olvidar un espacio al concatenar con `+`.
3. **Usa siempre `@Param("nombre")`** junto a `:nombre`: así no dependes de que el compilador conserve nombres de parámetros (`-parameters`).
4. **Booleanos y Enums**:
   - Booleanos: `e.active = true`, `e.cancelled = false`, o `e.active IS TRUE`.
   - Enums: pásalos como parámetro (`@Param("status") ShipmentStatus status`) siempre que puedas; si van fijos en la query, usa el nombre completamente cualificado (`com.acme.domain.ShipmentStatus.DELIVERED`).
5. **Tipos de retorno de agregaciones** (crítico para `SELECT new ...`):
   - `COUNT(...)` → `Long`
   - `AVG(...)` → `Double`
   - `SUM(Integer)` / `SUM(Long)` → `Long`
   - `SUM(Double)` / `SUM(Float)` → `Double`
   - `SUM(BigDecimal)` → `BigDecimal`
   - `MIN(...)` / `MAX(...)` → el mismo tipo del campo
6. **Cuidado con `NULL` en `SUM`/`AVG`**: si no hay filas coincidentes, `SUM` y `AVG` devuelven `NULL` (nunca `0`). Envuelve siempre con `COALESCE(SUM(x.amount), 0)`.
7. **`NOT EXISTS` > `LEFT JOIN` para negar relaciones 1:N**: si un padre tiene varios hijos y quieres descartarlo si *alguno* cumple una condición prohibida, usa **`NOT EXISTS`**. Un `LEFT JOIN` con `WHERE` mal planteado falla cuando el padre tiene un hijo válido y otro inválido.

---

## 1. Parámetros `@Param`, filtros y `ORDER BY`

### 1.1 Filtros compuestos, rangos de fechas, enums y ordenación con desempate

> **Escenario**: vuelos programados dentro de una ventana temporal, de un origen concreto, no cancelados, con plazas libres mínimas, ordenados por precio ascendente y, en caso de empate, por fecha de salida y código alfabético.

```java
package com.acme.aviation.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.aviation.model.Flight;
import com.acme.aviation.model.FlightStatus;

@Repository
public interface FlightRepository extends JpaRepository<Flight, Long> {

    /*
     * ENUNCIADO:
     * Devuelva los vuelos elegibles que despegan desde el aeropuerto de origen indicado (`origin`)
     * dentro del intervalo semiabierto [from, to) (es decir, con hora de salida igual o posterior
     * a `from` y estrictamente anterior a `to`). Un vuelo es elegible si cumple todas estas condiciones:
     * - Su estado (`status`) coincide con el indicado y no está cancelado (`cancelled` es falso).
     * - Dispone de al menos `minSeats` plazas libres (`availableSeats`).
     * - Su precio base (`basePrice`) no supera `maxPrice`.
     * Los vuelos deben devolverse ordenados por precio base de menor a mayor; en caso de empate,
     * por fecha/hora de salida de la más temprana a la más tardía; y ante nuevo empate, por número
     * de vuelo (`flightNumber`) en orden alfabético.
     */
    @Query("""
            SELECT f
            FROM Flight f
            WHERE f.originCode = :origin
              AND f.status = :status
              AND f.cancelled = false
              AND f.availableSeats >= :minSeats
              AND f.basePrice <= :maxPrice
              AND f.departureTime >= :from
              AND f.departureTime < :to
            ORDER BY f.basePrice ASC, f.departureTime ASC, f.flightNumber ASC
            """)
    List<Flight> findEligibleFlights(
            @Param("origin") String origin,
            @Param("status") FlightStatus status,
            @Param("minSeats") Integer minSeats,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
```

### 1.2 Búsqueda de texto insensible a mayúsculas (`LOWER` + `LIKE CONCAT`)

> **Trampa típica**: en JPQL no escribas `LIKE '%:text%'` (eso busca literalmente la cadena `:text`). Usa `CONCAT('%', LOWER(:text), '%')`.

```java
package com.acme.catalog.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.catalog.model.Book;

@Repository
public interface BookRepository extends JpaRepository<Book, Long> {

    /*
     * ENUNCIADO:
     * Implemente una búsqueda en el catálogo activo de libros (`archived` es falso) a partir de una
     * palabra clave (`keyword`), sin distinguir entre mayúsculas y minúsculas. Un libro coincide si:
     * - Su título (`title`) contiene `keyword` en cualquier posición, O bien
     * - Su ISBN (`isbn`) empieza por `keyword`.
     * Devuelva los libros ordenados del más reciente al más antiguo según su año de publicación
     * (`publicationYear`) y, en caso de empate, alfabéticamente por título.
     */
    @Query("""
            SELECT b
            FROM Book b
            WHERE (LOWER(b.title) LIKE CONCAT('%', LOWER(:keyword), '%')
               OR  LOWER(b.isbn)  LIKE CONCAT(LOWER(:keyword), '%'))
              AND b.archived = false
            ORDER BY b.publicationYear DESC, b.title ASC
            """)
    List<Book> searchActiveCatalog(@Param("keyword") String keyword);
}
```

### 1.3 Filtros opcionales dinámicos (sin `Criteria`) y orden con nulos al final

> **Escenario**: buscador donde cualquier parámetro puede llegar `null` (si es `null`, no filtra). Además, se ordena por valoración descendente mandando los `null` al final con `CASE WHEN`.

```java
package com.acme.catalog.repository;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.catalog.model.Product;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    /*
     * ENUNCIADO:
     * Filtre los productos del catálogo aplicando únicamente los criterios cuyos parámetros NO sean
     * nulos: categoría exacta (`category`), precio mínimo (`minPrice`), precio máximo (`maxPrice`)
     * y disponibilidad en almacén (si `inStockOnly` es verdadero, exigir `stock > 0`; si es nulo o
     * falso, incluir también productos sin stock).
     * Ordene los resultados por valoración (`rating`) de mayor a menor, colocando siempre al final
     * los productos cuya valoración sea nula, y desempatando alfabéticamente por nombre (`name`).
     */
    @Query("""
            SELECT p
            FROM Product p
            WHERE (:category IS NULL OR p.category = :category)
              AND (:minPrice IS NULL OR p.price >= :minPrice)
              AND (:maxPrice IS NULL OR p.price <= :maxPrice)
              AND (:inStockOnly IS NULL OR :inStockOnly = false OR p.stock > 0)
            ORDER BY
              CASE WHEN p.rating IS NULL THEN 1 ELSE 0 END ASC,
              p.rating DESC,
              p.name ASC
            """)
    List<Product> filterProducts(
            @Param("category") String category,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("inStockOnly") Boolean inStockOnly);
}
```

---

## 2. `INNER JOIN`, `LEFT JOIN`, joins encadenados y `LEFT JOIN FETCH`

### 2.1 `INNER JOIN` y joins encadenados (navegación multi-nivel)

> **Escenario**: envíos (`Shipment`) → pedido (`Order`) → cliente (`Customer`) → país (`Country`). Solo devuelve envíos cuyo cliente pertenece a un país dado y contienen al menos una línea de un fabricante concreto (`DISTINCT` evita duplicados al hacer join con colecciones `@OneToMany`).

```java
package com.acme.logistics.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.logistics.model.Shipment;

@Repository
public interface ShipmentRepository extends JpaRepository<Shipment, Long> {

    /*
     * ENUNCIADO:
     * Devuelva, sin duplicados, los envíos (`Shipment`) expedidos a partir de la fecha `since`
     * (inclusive) cuyo pedido asociado pertenezca a un cliente residente en el país con código ISO
     * `isoCode` y que incluya al menos una línea de pedido de un producto fabricado por `manufacturer`.
     * Ordene los envíos del más reciente al más antiguo según `dispatchedAt` y, en caso de empate,
     * por código de seguimiento (`trackingCode`) en orden alfabético.
     */
    @Query("""
            SELECT DISTINCT s
            FROM Shipment s
            INNER JOIN s.order o
            INNER JOIN o.customer c
            INNER JOIN c.country country
            INNER JOIN o.lines l
            INNER JOIN l.product p
            WHERE country.isoCode = :isoCode
              AND p.manufacturer = :manufacturer
              AND s.dispatchedAt >= :since
            ORDER BY s.dispatchedAt DESC, s.trackingCode ASC
            """)
    List<Shipment> findByCountryAndManufacturerSince(
            @Param("isoCode") String isoCode,
            @Param("manufacturer") String manufacturer,
            @Param("since") LocalDate since);
}
```

### 2.2 `LEFT JOIN` con condición en `ON` (la trampa del `WHERE`)

> **Trampa de examen**: si haces `LEFT JOIN e.hijos h WHERE h.estado = 'PAID'`, SQL convierte tu `LEFT JOIN` en un `INNER JOIN` y pierdes los padres que no tienen hijos `'PAID'`. Pon el filtro del hijo en la cláusula **`ON`**.

```java
package com.acme.billing.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.billing.dto.ClientPaidSummary;
import com.acme.billing.model.Client;
import com.acme.billing.model.InvoiceStatus;

@Repository
public interface ClientRepository extends JpaRepository<Client, Long> {

    /*
     * ENUNCIADO:
     * Para todos los clientes activos (`active` es verdadero), devuelva un resumen (`ClientPaidSummary`)
     * con su identificador, nombre legal, el número de facturas en estado `status` emitidas desde
     * `since` (inclusive) y el importe total acumulado de dichas facturas.
     * IMPORTANTE: los clientes activos que NO tengan ninguna factura que cumpla ese criterio deben
     * aparecer igualmente en el resultado con 0 facturas y 0.0 de importe total.
     * Ordene de mayor a menor importe acumulado y, en caso de empate, alfabéticamente por nombre legal.
     */
    @Query("""
            SELECT new com.acme.billing.dto.ClientPaidSummary(
                c.id,
                c.legalName,
                COUNT(i.id),
                COALESCE(SUM(i.totalAmount), 0.0)
            )
            FROM Client c
            LEFT JOIN c.invoices i
              ON i.status = :status
             AND i.issuedDate >= :since
            WHERE c.active = true
            GROUP BY c.id, c.legalName
            ORDER BY COALESCE(SUM(i.totalAmount), 0.0) DESC, c.legalName ASC
            """)
    List<ClientPaidSummary> summarizeActiveClientsWithOptionalInvoices(
            @Param("status") InvoiceStatus status,
            @Param("since") LocalDate since);
}
```

### 2.3 `LEFT JOIN FETCH` (evitar problema N+1 y `LazyInitializationException`)

> **Reglas críticas de `JOIN FETCH`**:
> - Carga la asociación `LAZY` en una sola consulta SQL.
> - **No pongas alias para filtrar una colección en `JOIN FETCH`** con condiciones restrictivas si esperas que la entidad conserve su colección completa (corrompe el caché de primer nivel de Hibernate). Filtra por el padre o usa una consulta separada.
> - **Evita `MultipleBagFetchException`**: nunca hagas `JOIN FETCH` de **dos colecciones `List`** a la vez en la misma query (sí puedes hacer `JOIN FETCH` de 1 `List` + varios `@ManyToOne`, o dividir en 2 queries).

```java
package com.acme.streaming.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.streaming.model.Series;

@Repository
public interface SeriesRepository extends JpaRepository<Series, Long> {

    /*
     * ENUNCIADO:
     * Obtenga el detalle completo de la serie con identificador `id` cargando en una única consulta
     * SQL (sin disparar consultas adicionales N+1 ni `LazyInitializationException`) tanto su estudio
     * (`studio`) como todas sus temporadas (`seasons`), incluso si la serie aún no tiene temporadas
     * o estudio asignado.
     */
    @Query("""
            SELECT DISTINCT s
            FROM Series s
            LEFT JOIN FETCH s.studio
            LEFT JOIN FETCH s.seasons
            WHERE s.id = :id
            """)
    Optional<Series> findDetailedById(@Param("id") Long id);

    /*
     * ENUNCIADO:
     * Devuelva todas las series publicadas (`published` es verdadero) producidas por estudios cuyo
     * código de país sea `countryCode`, precargando en la misma consulta el estudio y las temporadas
     * de cada serie para evitar el problema N+1.
     * Las series deben devolverse sin duplicados y ordenadas alfabéticamente por título (`title`).
     */
    @Query("""
            SELECT DISTINCT s
            FROM Series s
            LEFT JOIN FETCH s.studio st
            LEFT JOIN FETCH s.seasons
            WHERE st.countryCode = :countryCode
              AND s.published = true
            ORDER BY s.title ASC
            """)
    List<Series> findPublishedByStudioCountryWithSeasons(@Param("countryCode") String countryCode);
}
```

---

## 3. Colecciones: `IS EMPTY`, `SIZE()`, `MEMBER OF`, `IN`

> **Sintaxis clave**:
> - `e.coleccion IS EMPTY` / `IS NOT EMPTY`: comprueba si la colección `@OneToMany` / `@ManyToMany` / `@ElementCollection` tiene 0 elementos o al menos 1.
> - `SIZE(e.coleccion)`: número de elementos de la colección.
> - `:elemento MEMBER OF e.coleccion`: el elemento va **a la izquierda** y la colección **a la derecha**.
> - `e.campo IN :valores` / `NOT IN :valores`: ¡comprueba en Java que `:valores` no sea `null` ni vacía antes de invocar si tu motor BD rechaza `IN ()`!

```java
package com.acme.hr.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.hr.model.Department;
import com.acme.hr.model.Employee;
import com.acme.hr.model.Skill;

@Repository
public interface TeamCollectionRepository extends JpaRepository<Employee, Long> {

    /*
     * ENUNCIADO:
     * Devuelva los empleados activos (`active` es verdadero) que NO tengan ninguna certificación
     * registrada en su colección `certifications`.
     * Ordene por fecha de contratación (`hireDate`) de más antiguo a más reciente y, en caso de
     * empate, por apellido (`lastName`) en orden alfabético.
     */
    @Query("""
            SELECT e
            FROM Employee e
            WHERE e.certifications IS EMPTY
              AND e.active = true
            ORDER BY e.hireDate ASC, e.lastName ASC
            """)
    List<Employee> findActiveWithoutCertifications();

    /*
     * ENUNCIADO:
     * Devuelva los empleados que posean al menos una habilidad (`skills` no vacía) y cuyo número
     * total de habilidades esté comprendido entre `minSkills` y `maxSkills` (ambos inclusive).
     * Ordene de mayor a menor número de habilidades y, en caso de empate, por apellido (`lastName`)
     * en orden alfabético.
     */
    @Query("""
            SELECT e
            FROM Employee e
            WHERE e.skills IS NOT EMPTY
              AND SIZE(e.skills) >= :minSkills
              AND SIZE(e.skills) <= :maxSkills
            ORDER BY SIZE(e.skills) DESC, e.lastName ASC
            """)
    List<Employee> findBySkillCountRange(
            @Param("minSkills") int minSkills,
            @Param("maxSkills") int maxSkills);

    /*
     * ENUNCIADO:
     * Devuelva los empleados que posean la habilidad `requiredSkill` en su colección `skills`,
     * descartando a todos aquellos que tengan la habilidad `excludedSkill`.
     * Ordene los resultados alfabéticamente por apellido (`lastName`).
     */
    @Query("""
            SELECT e
            FROM Employee e
            WHERE :requiredSkill MEMBER OF e.skills
              AND :excludedSkill NOT MEMBER OF e.skills
            ORDER BY e.lastName ASC
            """)
    List<Employee> findWithRequiredAndWithoutExcludedSkill(
            @Param("requiredSkill") Skill requiredSkill,
            @Param("excludedSkill") Skill excludedSkill);

    /*
     * ENUNCIADO:
     * Devuelva los empleados que tengan asignada la etiqueta `tag` en su colección `@ElementCollection`
     * `tags`, pertenezcan a alguno de los departamentos de `departments` y cuyo tipo de contrato
     * (`contractType`) NO esté incluido en `excludedContracts`.
     * Ordene por nombre de departamento en orden alfabético y, en caso de empate, por apellido.
     */
    @Query("""
            SELECT e
            FROM Employee e
            WHERE :tag MEMBER OF e.tags
              AND e.department IN :departments
              AND e.contractType NOT IN :excludedContracts
            ORDER BY e.department.name ASC, e.lastName ASC
            """)
    List<Employee> findByTagAndDepartmentsExcludingContracts(
            @Param("tag") String tag,
            @Param("departments") Collection<Department> departments,
            @Param("excludedContracts") Collection<String> excludedContracts);
}
```

---

## 4. Agregaciones: `COUNT`, `AVG`, `SUM`, `MAX`, `MIN`, `GROUP BY`, `HAVING`

### 4.1 Resumen completo con `GROUP BY` y `HAVING`

> **Regla SQL/JPQL**: toda columna en `SELECT` que NO esté dentro de una función de agregación (`COUNT`, `SUM`, `AVG`, `MIN`, `MAX`) **debe aparecer en `GROUP BY`**.

```java
package com.acme.ecommerce.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.ecommerce.dto.VendorMetricsDto;
import com.acme.ecommerce.model.OrderStatus;
import com.acme.ecommerce.model.PurchaseOrder;

@Repository
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    /*
     * ENUNCIADO:
     * Calcule las métricas de ventas por proveedor (`VendorMetricsDto`: id, nombre, número de pedidos
     * distintos, facturación total, ticket medio, pedido mínimo y pedido máximo) considerando únicamente
     * los pedidos en estado `status` creados a partir de `since` (inclusive).
     * Incluya solo los proveedores que alcancen al menos `minOrders` pedidos y un importe medio por
     * pedido igual o superior a `minAvgTicket`.
     * Ordene por facturación total de mayor a menor y, en caso de empate, por nombre de proveedor
     * en orden alfabético.
     */
    @Query("""
            SELECT new com.acme.ecommerce.dto.VendorMetricsDto(
                v.id,
                v.name,
                COUNT(DISTINCT o.id),
                COALESCE(SUM(o.totalAmount), :zero),
                AVG(o.totalAmount),
                MIN(o.totalAmount),
                MAX(o.totalAmount)
            )
            FROM PurchaseOrder o
            JOIN o.vendor v
            WHERE o.status = :status
              AND o.createdAt >= :since
            GROUP BY v.id, v.name
            HAVING COUNT(DISTINCT o.id) >= :minOrders
               AND AVG(o.totalAmount) >= :minAvgTicket
            ORDER BY SUM(o.totalAmount) DESC, v.name ASC
            """)
    List<VendorMetricsDto> findTopVendorMetrics(
            @Param("status") OrderStatus status,
            @Param("since") LocalDateTime since,
            @Param("minOrders") Long minOrders,
            @Param("minAvgTicket") Double minAvgTicket,
            @Param("zero") BigDecimal zero);
}
```

### 4.2 Agregación escalar directa (devolviendo un único valor o `Optional`)

```java
package com.acme.ecommerce.repository;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.ecommerce.model.OrderStatus;
import com.acme.ecommerce.model.PurchaseOrder;

@Repository
public interface OrderStatsRepository extends JpaRepository<PurchaseOrder, Long> {

    /*
     * ENUNCIADO:
     * Devuelva la suma total gastada (`totalAmount`) por el cliente con identificador `customerId`
     * en sus pedidos que se encuentren en estado `status`. Si el cliente no tiene ningún pedido en
     * ese estado, debe devolverse el valor `zero` (`BigDecimal.ZERO`) en lugar de `null`.
     */
    @Query("""
            SELECT COALESCE(SUM(o.totalAmount), :zero)
            FROM PurchaseOrder o
            WHERE o.customer.id = :customerId
              AND o.status = :status
            """)
    BigDecimal sumCustomerSpend(
            @Param("customerId") Long customerId,
            @Param("status") OrderStatus status,
            @Param("zero") BigDecimal zero);

    /*
     * ENUNCIADO:
     * Calcule el importe medio (`totalAmount`) de todos los pedidos que se encuentren en estado
     * `status`. Si no existe ningún pedido en ese estado, devuelva un `Optional.empty()`.
     */
    @Query("""
            SELECT AVG(o.totalAmount)
            FROM PurchaseOrder o
            WHERE o.status = :status
            """)
    Optional<Double> findAverageOrderAmount(@Param("status") OrderStatus status);
}
```

### 4.3 División relacional: "Contiene TODOS los elementos de una lista"

> **Clásico de examen**: "Encuentra las recetas que contengan **todos** los ingredientes indicados en `:ingredientNames`".
> La receta pasa la lista de nombres y su tamaño exacto (`(long) ingredientNames.size()`). ¡Imprescindible `COUNT(DISTINCT ...)` por si hubiera duplicados!

```java
package com.acme.cooking.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.cooking.model.Recipe;

@Repository
public interface RecipeRepository extends JpaRepository<Recipe, Long> {

    /*
     * ENUNCIADO:
     * Devuelva las recetas publicadas (`published` es verdadero) que contengan TODOS los ingredientes
     * indicados en `ingredientNames` (pudiendo contener además otros ingredientes adicionales).
     * El parámetro `requiredCount` recibe el número de ingredientes distintos de `ingredientNames`.
     * Por ejemplo, si `ingredientNames` = ["ajo", "aceite", "sal"] (`requiredCount` = 3), una receta
     * que solo tenga "ajo" y "sal" NO debe aparecer; una receta con "ajo", "aceite", "sal" y "tomate"
     * SÍ debe aparecer.
     * Ordene por tiempo de preparación (`prepMinutes`) de menor a mayor y, en caso de empate,
     * alfabéticamente por título (`title`).
     */
    @Query("""
            SELECT r
            FROM Recipe r
            JOIN r.ingredients i
            WHERE i.name IN :ingredientNames
              AND r.published = true
            GROUP BY r
            HAVING COUNT(DISTINCT i.name) = :requiredCount
            ORDER BY r.prepMinutes ASC, r.title ASC
            """)
    List<Recipe> findRecipesContainingAllIngredients(
            @Param("ingredientNames") Collection<String> ingredientNames,
            @Param("requiredCount") long requiredCount);
}
```

---

## 5. Subconsultas de Nivel Examen: `EXISTS`, `NOT EXISTS`, `ALL`, `ANY` y Escalares

> Esta es la sección más importante para ejercicios complejos de 2 puntos. Lee con calma la lógica booleana de cada patrón antes de adaptarlo.

### 5.1 Exclusión de solapes de intervalos (`NOT EXISTS`)

> **Matemática de solape de intervalos (memorizar)**:
> Dado un intervalo de consulta `[from, to)` y un registro existente `[start, end)`:
> - **Bordes excluyentes** (si uno termina exactamente en `from` o empieza exactamente en `to`, **NO** solapa):
>   $$\text{solapa} \iff \text{registro.start} < \text{:to} \;\land\; \text{registro.end} > \text{:from}$$
> - **Bordes incluyentes** (si tocar el mismo instante **SÍ** se considera solape):
>   $$\text{solapa} \iff \text{registro.start} \le \text{:to} \;\land\; \text{registro.end} \ge \text{:from}$$
>
> Esta fórmula cubre automáticamente los **4 casos de solape**: empieza antes y acaba dentro, empieza dentro y acaba después, contenido dentro, y envolvente total.

> **Escenario (flota de vehículos)**: devolver furgonetas operativas cuya carga útil sea `>= :minPayloadKg` y que no tengan ninguna orden de mantenimiento **no anulada** (`aborted = false`) que se solape con `[from, to)` (bordes excluyentes). Ordenadas por carga útil ascendente y matrícula alfabética.

```java
package com.acme.fleet.repository;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.fleet.model.Van;

@Repository
public interface VanRepository extends JpaRepository<Van, Long> {

    /*
     * ENUNCIADO:
     * Devuelva las furgonetas (`Van`) disponibles durante el intervalo que empieza en `from` y
     * termina en `to`. Una furgoneta está disponible si cumple todas estas condiciones:
     * - Está operativa (`operational` es verdadero) y su carga útil (`payloadKg`) es mayor o igual
     *   que `minPayloadKg`.
     * - No tiene ninguna ventana de mantenimiento (`MaintenanceWindow`) no anulada (`aborted` es
     *   falso) que se solape con el intervalo [from, to). Una ventana se solapa si empieza antes
     *   de `to` y termina después de `from` (por tanto, si termina exactamente en `from` o empieza
     *   exactamente en `to`, NO se solapa).
     * - Las ventanas anuladas (`aborted` es verdadero) y las de otras furgonetas no se tienen en cuenta.
     * Ordene por carga útil de menor a mayor y, en caso de empate, por matrícula (`licensePlate`)
     * en orden alfabético.
     */
    @Query("""
            SELECT v
            FROM Van v
            WHERE v.operational = true
              AND v.payloadKg >= :minPayloadKg
              AND NOT EXISTS (
                  SELECT m.id
                  FROM MaintenanceWindow m
                  WHERE m.van = v
                    AND m.aborted = false
                    AND m.startTime < :to
                    AND m.endTime > :from
              )
            ORDER BY v.payloadKg ASC, v.licensePlate ASC
            """)
    List<Van> findAvailableVans(
            @Param("minPayloadKg") Integer minPayloadKg,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
```

> **Variante con intervalos que pueden quedar "abiertos" (`endTime IS NULL` = sigue activo hoy)**:
> Sustituye `m.endTime > :from` por `(m.endTime IS NULL OR m.endTime > :from)`.

### 5.2 Cuantificación universal: "TODOS los hijos cumplen X" (`NOT EXISTS` + `EXISTS`)

> **Ley lógica (De Morgan)**:
> "Todos los hijos de `p` cumplen `C`" $\equiv$ "**No existe** ningún hijo de `p` que **NO** cumpla `C`".
> **Trampa clásica**: si un padre tiene **0 hijos**, `NOT EXISTS` se evalúa a `TRUE` (verdad vacua). Si el enunciado exige que el padre tenga al menos un hijo, añade **`AND EXISTS (...)`** o **`AND p.tasks IS NOT EMPTY`**.

> **Escenario (gestión de proyectos)**: proyectos activos que tienen **al menos una tarea** y en los que **todas** sus tareas no archivadas tienen estado `DONE` y horas registradas `> 0`.

```java
package com.acme.pm.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.pm.model.Project;
import com.acme.pm.model.TaskStatus;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    /*
     * ENUNCIADO:
     * Devuelva los proyectos activos (`active` es verdadero) listos para cierre. Un proyecto está
     * listo para cierre si cumple todas estas condiciones:
     * - Tiene al menos una tarea no archivada (`archived` es falso). Un proyecto sin tareas activas
     *   NO se considera listo para cierre.
     * - TODAS sus tareas no archivadas tienen estado `doneStatus` y más de 0 horas registradas
     *   (`loggedHours > 0`).
     * - Las tareas archivadas (`archived` es verdadero) se ignoran.
     * Ordene los proyectos por fecha límite (`deadline`) de más próxima a más lejana y, en caso de
     * empate, por código (`code`) en orden alfabético.
     */
    @Query("""
            SELECT p
            FROM Project p
            WHERE p.active = true
              AND EXISTS (
                  SELECT t1.id
                  FROM Task t1
                  WHERE t1.project = p
                    AND t1.archived = false
              )
              AND NOT EXISTS (
                  SELECT t2.id
                  FROM Task t2
                  WHERE t2.project = p
                    AND t2.archived = false
                    AND (t2.status <> :doneStatus OR t2.loggedHours <= 0)
              )
            ORDER BY p.deadline ASC, p.code ASC
            """)
    List<Project> findReadyToCloseProjects(@Param("doneStatus") TaskStatus doneStatus);
}
```

### 5.3 Ausencia condicional vs presencia obligatoria (`EXISTS` + `NOT EXISTS` combinados)

> **Escenario (sensores industriales)**: estaciones operativas que **sí** han emitido al menos una lectura desde `:since`, pero **no** tienen ninguna alerta de severidad `CRITICAL` sin resolver (`resolved = false`).

```java
package com.acme.iot.repository;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.iot.model.AlertSeverity;
import com.acme.iot.model.Station;

@Repository
public interface StationRepository extends JpaRepository<Station, Long> {

    /*
     * ENUNCIADO:
     * Devuelva las estaciones de telemetría habilitadas (`enabled` es verdadero) que se encuentran
     * reportando en estado saludable. Una estación cumple este criterio si:
     * - Ha registrado al menos una lectura (`TelemetryReading`) con fecha igual o posterior a `since`.
     * - NO tiene ninguna alerta (`StationAlert`) de severidad `critical` que siga sin resolver
     *   (`resolved` es falso). Las alertas ya resueltas o de otra severidad no descartan la estación.
     * Ordene por zona (`zone`) en orden alfabético y, en caso de empate, por número de serie
     * (`serialNumber`) en orden alfabético.
     */
    @Query("""
            SELECT st
            FROM Station st
            WHERE st.enabled = true
              AND EXISTS (
                  SELECT r.id
                  FROM TelemetryReading r
                  WHERE r.station = st
                    AND r.recordedAt >= :since
              )
              AND NOT EXISTS (
                  SELECT a.id
                  FROM StationAlert a
                  WHERE a.station = st
                    AND a.severity = :critical
                    AND a.resolved = false
              )
            ORDER BY st.zone ASC, st.serialNumber ASC
            """)
    List<Station> findHealthyReportingStations(
            @Param("since") LocalDateTime since,
            @Param("critical") AlertSeverity critical);
}
```

### 5.4 Subconsultas con `ALL` y `ANY` / `SOME`

> **Regla clave**:
> - `x > ALL (subconsulta)`: `x` es mayor que **cada uno** de los valores devueltos. **Ojo**: si la subconsulta devuelve algún `NULL`, `> ALL` devuelve falso; filtra `IS NOT NULL` dentro de la subconsulta.
> - `x > ANY (subconsulta)` (sinónimo: `SOME`): `x` es mayor que **al menos uno** de los valores devueltos.

```java
package com.acme.auction.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.auction.model.Bid;

@Repository
public interface BidRepository extends JpaRepository<Bid, Long> {

    /*
     * ENUNCIADO:
     * Devuelva las pujas no retiradas (`retracted` es falso) cuyo importe (`amount`) sea
     * estrictamente superior al importe de TODAS las pujas no retiradas registradas en lotes de
     * la categoría `referenceCategory` (ignorando posibles importes nulos).
     * Ordene por importe de mayor a menor y, en caso de empate, por instante de la puja (`placedAt`)
     * de la más antigua a la más reciente.
     */
    @Query("""
            SELECT b
            FROM Bid b
            WHERE b.retracted = false
              AND b.amount > ALL (
                  SELECT ref.amount
                  FROM Bid ref
                  WHERE ref.lot.category = :referenceCategory
                    AND ref.retracted = false
                    AND ref.amount IS NOT NULL
              )
            ORDER BY b.amount DESC, b.placedAt ASC
            """)
    List<Bid> findBidsHigherThanAllInCategory(@Param("referenceCategory") String referenceCategory);

    /*
     * ENUNCIADO:
     * Devuelva las pujas no retiradas (`retracted` es falso) realizadas sobre el lote `lotId`
     * cuyo importe (`amount`) sea mayor o igual que el de AL MENOS UNA oferta directa (`DirectOffer`)
     * aceptada (`accepted` es verdadero) sobre ese mismo lote.
     * Ordene por importe de mayor a menor y, en caso de empate, por instante de la puja (`placedAt`)
     * de más antigua a más reciente.
     */
    @Query("""
            SELECT b
            FROM Bid b
            WHERE b.lot.id = :lotId
              AND b.retracted = false
              AND b.amount >= ANY (
                  SELECT o.offeredAmount
                  FROM DirectOffer o
                  WHERE o.lot.id = :lotId
                    AND o.accepted = true
                    AND o.offeredAmount IS NOT NULL
              )
            ORDER BY b.amount DESC, b.placedAt ASC
            """)
    List<Bid> findBidsBeatingAnyAcceptedDirectOffer(@Param("lotId") Long lotId);
}
```

### 5.5 Subconsultas escalares y "máximo por grupo" (correlacionada)

> **Escenario 1**: jugadores cuyo índice ELO supera la media de los jugadores activos de su propia liga.
> **Escenario 2**: última puntuación (`MatchScore`, la de fecha máxima) registrada por cada jugador en una temporada.

```java
package com.acme.esports.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.esports.model.MatchScore;
import com.acme.esports.model.Player;

@Repository
public interface LeaderboardRepository extends JpaRepository<Player, Long> {

    /*
     * ENUNCIADO:
     * Devuelva los jugadores activos (`active` es verdadero) cuyo índice ELO (`eloRating`) sea
     * estrictamente superior a la media de ELO de todos los jugadores activos de su propia liga.
     * Ordene por nivel de liga (`league.tier`) ascendente; en caso de empate, por ELO de mayor a
     * menor; y ante nuevo empate, alfabéticamente por apodo (`nickname`).
     */
    @Query("""
            SELECT p
            FROM Player p
            WHERE p.active = true
              AND p.eloRating > (
                  SELECT AVG(p2.eloRating)
                  FROM Player p2
                  WHERE p2.league = p.league
                    AND p2.active = true
              )
            ORDER BY p.league.tier ASC, p.eloRating DESC, p.nickname ASC
            """)
    List<Player> findPlayersAboveTheirLeagueAverage();

    /*
     * ENUNCIADO:
     * Para la temporada `seasonCode`, devuelva el registro de puntuación (`MatchScore`) más reciente
     * (el de mayor `playedAt`) de cada jugador que haya disputado al menos una partida en dicha
     * temporada.
     * Ordene por puntuación (`points`) de mayor a menor y, en caso de empate, alfabéticamente por
     * el apodo del jugador (`player.nickname`).
     */
    @Query("""
            SELECT ms
            FROM MatchScore ms
            WHERE ms.seasonCode = :seasonCode
              AND ms.playedAt = (
                  SELECT MAX(ms2.playedAt)
                  FROM MatchScore ms2
                  WHERE ms2.player = ms.player
                    AND ms2.seasonCode = :seasonCode
              )
            ORDER BY ms.points DESC, ms.player.nickname ASC
            """)
    List<MatchScore> findLatestScorePerPlayerInSeason(@Param("seasonCode") String seasonCode);
}
```

---

## 6. Proyecciones: Java `record` e Interfaces (`AS alias`)

### 6.1 Proyección con Java `record` (`SELECT new ...`)

> **Requisitos estrictos**:
> 1. Usar el **nombre completamente cualificado** (`paquete.NombreRecord`) dentro de `SELECT new ...`.
> 2. El orden y los **tipos exactos** de los campos del `record` deben coincidir con los devueltos por JPQL (`Long` para `COUNT`, `Double` para `AVG`).
> 3. Si es una clase interna estática, usar `$` (`com.acme.repo.MyRepo$SummaryDto`), aunque es mucho más limpio y seguro definir el `record` en su propio archivo `.java`.

```java
package com.acme.hospital.dto;

public record DoctorWorkloadDto(
        Long doctorId,
        String fullName,
        String specialty,
        Long appointmentCount,
        Double averageDurationMinutes) {
}
```

```java
package com.acme.hospital.repository;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.hospital.dto.DoctorWorkloadDto;
import com.acme.hospital.model.AppointmentStatus;
import com.acme.hospital.model.Doctor;

@Repository
public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    /*
     * ENUNCIADO:
     * Para todos los médicos activos (`active` es verdadero), devuelva una proyección `DoctorWorkloadDto`
     * con su id, nombre completo ("nombre apellido"), especialidad, total de citas en estado `status`
     * programadas en el intervalo semiabierto [from, to) y duración media en minutos de dichas citas.
     * Los médicos activos sin ninguna cita en ese estado e intervalo deben incluirse con 0 citas y
     * 0.0 de duración media.
     * Ordene por número de citas de mayor a menor y, en caso de empate, por apellido en orden alfabético.
     */
    @Query("""
            SELECT new com.acme.hospital.dto.DoctorWorkloadDto(
                d.id,
                CONCAT(d.firstName, ' ', d.lastName),
                d.specialty,
                COUNT(a.id),
                COALESCE(AVG(a.durationMinutes), 0.0)
            )
            FROM Doctor d
            LEFT JOIN d.appointments a
              ON a.status = :status
             AND a.scheduledAt >= :from
             AND a.scheduledAt < :to
            WHERE d.active = true
            GROUP BY d.id, d.firstName, d.lastName, d.specialty
            ORDER BY COUNT(a.id) DESC, d.lastName ASC
            """)
    List<DoctorWorkloadDto> findDoctorWorkloads(
            @Param("status") AppointmentStatus status,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
```

### 6.2 Proyección con Interface (`AS alias`)

> **Cuándo preferirla**: obligatoria en `nativeQuery = true` (donde `SELECT new` no existe) y comodísima en JPQL porque no exige escribir paquetes largos.
> **Regla de oro**: cada `AS alias` en la query debe coincidir **exactamente** (camelCase) con el nombre del método `get<Alias>()` de la interfaz.

```java
package com.acme.hospital.projection;

public interface SpecialtyLoadProjection {
    String getSpecialty();
    Long getDoctorCount();
    Long getCompletedAppointments();
    Double getAvgDuration();
}
```

```java
package com.acme.hospital.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.hospital.model.AppointmentStatus;
import com.acme.hospital.model.Doctor;
import com.acme.hospital.projection.SpecialtyLoadProjection;

@Repository
public interface SpecialtyStatsRepository extends JpaRepository<Doctor, Long> {

    /*
     * ENUNCIADO:
     * Agrupe los médicos por especialidad (`specialty`) y devuelva una proyección `SpecialtyLoadProjection`
     * con el nombre de la especialidad, el número de médicos distintos, el total de citas en estado
     * `status` y la duración media de dichas citas (0.0 si no hay citas en ese estado).
     * Incluya únicamente las especialidades que cuenten con al menos `minDoctors` médicos.
     * Ordene por número de citas de mayor a menor y, en caso de empate, alfabéticamente por especialidad.
     */
    @Query("""
            SELECT d.specialty AS specialty,
                   COUNT(DISTINCT d.id) AS doctorCount,
                   COUNT(a.id) AS completedAppointments,
                   COALESCE(AVG(a.durationMinutes), 0.0) AS avgDuration
            FROM Doctor d
            LEFT JOIN d.appointments a ON a.status = :status
            GROUP BY d.specialty
            HAVING COUNT(DISTINCT d.id) >= :minDoctors
            ORDER BY COUNT(a.id) DESC, d.specialty ASC
            """)
    List<SpecialtyLoadProjection> findSpecialtyLoadSummary(
            @Param("status") AppointmentStatus status,
            @Param("minDoctors") Long minDoctors);
}
```

---

## 7. Paginación: `Pageable`, `Page<T>`, `Slice<T>` y `countQuery`

> **Reglas críticas de paginación**:
> - `Page<T>` ejecuta **2 queries** (datos + `COUNT` total). Si tu consulta tiene `JOIN`, `DISTINCT` o `GROUP BY`, escribe siempre un **`countQuery`** explícito para evitar errores de parseo o conteos inflados.
> - `Slice<T>` solo pide `pageSize + 1` filas para saber si `hasNext()` es `true`, sin lanzar `COUNT` (ideal para scroll infinito o grandes volúmenes).
> - **Nunca pagines directamente una query con `LEFT JOIN FETCH` sobre colecciones `@OneToMany`**: Hibernate trae todas las filas a RAM y emite el warning `HHH90003004`. Usa el **patrón en 2 pasos** (paginar IDs → `JOIN FETCH` por `IN :ids`).

```java
package com.acme.ticketing.repository;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.ticketing.dto.TicketSummaryDto;
import com.acme.ticketing.model.SupportTicket;
import com.acme.ticketing.model.TicketPriority;

@Repository
public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    /*
     * ENUNCIADO:
     * Devuelva una página (`Page<SupportTicket>`) con los tickets no resueltos (`resolved` es falso)
     * cuya prioridad sea `priority` y que tengan asignada al menos una etiqueta cuyo nombre pertenezca
     * a `tagNames`, sin tickets duplicados y con un conteo exacto del total de tickets distintos en
     * la `countQuery`.
     */
    @Query(
            value = """
                    SELECT DISTINCT t
                    FROM SupportTicket t
                    JOIN t.tags tag
                    WHERE t.priority = :priority
                      AND t.resolved = false
                      AND tag.name IN :tagNames
                    """,
            countQuery = """
                    SELECT COUNT(DISTINCT t.id)
                    FROM SupportTicket t
                    JOIN t.tags tag
                    WHERE t.priority = :priority
                      AND t.resolved = false
                      AND tag.name IN :tagNames
                    """)
    Page<SupportTicket> findOpenByPriorityAndTags(
            @Param("priority") TicketPriority priority,
            @Param("tagNames") List<String> tagNames,
            Pageable pageable);

    /*
     * ENUNCIADO:
     * Devuelva de forma paginada (`Page<TicketSummaryDto>`) el identificador, asunto y número total
     * de comentarios de cada ticket creado a partir de `since` (inclusive), incluyendo con 0
     * comentarios aquellos tickets que todavía no tengan ninguno.
     */
    @Query(
            value = """
                    SELECT new com.acme.ticketing.dto.TicketSummaryDto(
                        t.id,
                        t.subject,
                        COUNT(c.id)
                    )
                    FROM SupportTicket t
                    LEFT JOIN t.comments c
                    WHERE t.createdAt >= :since
                    GROUP BY t.id, t.subject
                    """,
            countQuery = """
                    SELECT COUNT(t.id)
                    FROM SupportTicket t
                    WHERE t.createdAt >= :since
                    """)
    Page<TicketSummaryDto> findTicketSummariesSince(
            @Param("since") LocalDateTime since,
            Pageable pageable);

    /*
     * ENUNCIADO:
     * Devuelva un bloque paginado sin conteo total (`Slice<SupportTicket>`) con los tickets no
     * resueltos asignados al agente `agentId`, respetando el tamaño de página y la ordenación
     * indicados en `pageable` (útil para carga incremental / scroll infinito).
     */
    @Query("""
            SELECT t
            FROM SupportTicket t
            WHERE t.assignee.id = :agentId
              AND t.resolved = false
            """)
    Slice<SupportTicket> findOpenSliceForAgent(
            @Param("agentId") Long agentId,
            Pageable pageable);

    /*
     * ENUNCIADO (Patrón en 2 pasos para paginar evitando N+1 y sin paginar colecciones en memoria):
     * Paso A: devuelva de forma paginada únicamente los identificadores (`Page<Long>`) de los tickets
     * abiertos (`resolved` es falso) con prioridad `priority`.
     */
    @Query("""
            SELECT t.id
            FROM SupportTicket t
            WHERE t.priority = :priority
              AND t.resolved = false
            """)
    Page<Long> findOpenTicketIdsByPriority(
            @Param("priority") TicketPriority priority,
            Pageable pageable);

    /*
     * ENUNCIADO (Paso B del patrón en 2 pasos):
     * A partir de la lista de identificadores `ids` obtenida en el Paso A, cargue en una sola consulta
     * SQL los tickets completos junto con sus comentarios (`comments`) y su agente asignado (`assignee`),
     * ordenados por fecha de creación (`createdAt`) de más reciente a más antiguo.
     */
    @Query("""
            SELECT DISTINCT t
            FROM SupportTicket t
            LEFT JOIN FETCH t.comments
            LEFT JOIN FETCH t.assignee
            WHERE t.id IN :ids
            ORDER BY t.createdAt DESC
            """)
    List<SupportTicket> findAllWithDetailsByIds(@Param("ids") List<Long> ids);
}
```

---

## 8. Consultas Nativas (`nativeQuery = true`)

> **Diferencias clave respecto a JPQL**:
> 1. Usas nombres reales de **tablas y columnas SQL** (`snake_case`).
> 2. **No existe `SELECT new ...`**; para devolver datos calculados usa una **Interface Projection** y pon alias `AS` sin comillas que coincidan con el nombre del getter (`AS invoiceCount` → `getInvoiceCount()`). Spring Data JPA empareja los alias de forma *case-insensitive*, así que funciona igual en H2, MySQL y PostgreSQL (evita palabras reservadas como `year` o `month` como alias).
> 3. Si devuelves `Page<...>` en `nativeQuery = true`, **`countQuery` es obligatorio**.
> 4. Si pasas un `Enum` como parámetro a una nativa, pásalo como `String` (`status.name()`) si la columna es `VARCHAR`.

```java
package com.acme.analytics.projection;

import java.math.BigDecimal;

public interface MonthlyRevenueProjection {
    Integer getBillingYear();
    Integer getBillingMonth();
    Long getInvoiceCount();
    BigDecimal getTotalRevenue();
}
```

```java
package com.acme.analytics.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.acme.analytics.model.Invoice;
import com.acme.analytics.projection.MonthlyRevenueProjection;

@Repository
public interface InvoiceAnalyticsRepository extends JpaRepository<Invoice, Long> {

    /*
     * ENUNCIADO:
     * Mediante una consulta SQL nativa (`nativeQuery = true`), agrupe las facturas de la tabla
     * `invoices` cuyo estado sea `status` y cuya fecha de emisión (`issued_date`) sea igual o
     * posterior a `since` por año y mes de emisión.
     * Devuelva mediante `MonthlyRevenueProjection` el año, mes, número de facturas e importe neto
     * total (0 si es nulo) únicamente para los meses con al menos `minInvoices` facturas, ordenados
     * del mes más reciente al más antiguo y limitados a un máximo de `limit` resultados.
     */
    @Query(
            value = """
                    SELECT EXTRACT(YEAR FROM i.issued_date)  AS billingYear,
                           EXTRACT(MONTH FROM i.issued_date) AS billingMonth,
                           COUNT(i.id)                       AS invoiceCount,
                           COALESCE(SUM(i.net_amount), 0)    AS totalRevenue
                    FROM invoices i
                    WHERE i.status = :status
                      AND i.issued_date >= :since
                    GROUP BY EXTRACT(YEAR FROM i.issued_date),
                             EXTRACT(MONTH FROM i.issued_date)
                    HAVING COUNT(i.id) >= :minInvoices
                    ORDER BY EXTRACT(YEAR FROM i.issued_date) DESC,
                             EXTRACT(MONTH FROM i.issued_date) DESC
                    LIMIT :limit
                    """,
            nativeQuery = true)
    List<MonthlyRevenueProjection> findTopMonthlyRevenueNative(
            @Param("status") String status,
            @Param("since") LocalDate since,
            @Param("minInvoices") long minInvoices,
            @Param("limit") int limit);

    /*
     * ENUNCIADO:
     * Mediante una consulta SQL nativa paginada (`Page<Invoice>` + `countQuery` obligatoria),
     * devuelva las facturas de la tabla `invoices` en estado `status` pertenecientes a clientes
     * del país `countryCode`, ordenadas por fecha de emisión de más reciente a más antigua y, en
     * caso de empate, por identificador ascendente.
     */
    @Query(
            value = """
                    SELECT i.*
                    FROM invoices i
                    INNER JOIN customers c ON c.id = i.customer_id
                    WHERE c.country_code = :countryCode
                      AND i.status = :status
                    ORDER BY i.issued_date DESC, i.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM invoices i
                    INNER JOIN customers c ON c.id = i.customer_id
                    WHERE c.country_code = :countryCode
                      AND i.status = :status
                    """,
            nativeQuery = true)
    Page<Invoice> findInvoicesByCountryNative(
            @Param("countryCode") String countryCode,
            @Param("status") String status,
            Pageable pageable);
}
```

---

## 9. Checklist de depuración rápida en examen (60 segundos)

Antes de ejecutar tus tests o si falla el arranque de Spring (`BeanCreationException` / `QueryCreationException`), revisa en orden:

| Síntoma / Error | Causa más frecuente | Arreglo inmediato |
| :--- | :--- | :--- |
| `Could not resolve attribute '...' of '...'` | Usaste nombre de columna SQL (`start_time`) en vez del atributo Java (`startTime`) | Revisa el nombre exacto del campo en la `@Entity`. |
| `Entity '...' is not mapped` | Usaste nombre de tabla (`room_bookings`) en vez del nombre de la clase `@Entity` | Usa el nombre exacto de la clase Java (respetando mayúsculas). |
| `Named parameter not bound` / `For queries with named parameters...` | Falta `@Param("x")` o el nombre en `:x` tiene una errata | Iguala exactamente `@Param("foo")` con `:foo`. |
| `Cannot instantiate class ...` en `SELECT new` | El tipo de un campo del `record` no coincide con JPQL (ej. `Integer` en vez de `Long` para `COUNT`) | Cambia `COUNT` a `Long`, `AVG` a `Double` y verifica el paquete completo. |
| La proyección por interfaz devuelve todo `null` | El `AS alias` no coincide con el getter `getAlias()` | Añade `AS nombreExacto` para cada columna del `SELECT`. |
| El `LEFT JOIN` pierde entidades sin hijos | Pusiste la condición del hijo en el `WHERE` | Mueve la condición del hijo a `LEFT JOIN e.hijos h ON h.campo = ...`. |
| Devuelve entidades duplicadas | Hiciste `JOIN` con una colección `@OneToMany` / `@ManyToMany` | Añade `DISTINCT` (`SELECT DISTINCT e`) o reescribe el filtro como `EXISTS`. |
| El solape de fechas incluye o excluye bordes al revés | Confusión `<` vs `<=` | Borde **no** solapa → `start < :to AND end > :from`. Borde **sí** solapa → `start <= :to AND end >= :from`. |
| `NOT EXISTS` devuelve entidades con 0 hijos cuando no debería | Verdad vacua en cuantificación universal | Añade `AND EXISTS (SELECT h.id FROM Hijo h WHERE h.padre = p)` o `AND p.hijos IS NOT EMPTY`. |
| `Page<T>` falla al contar en `GROUP BY` / `nativeQuery` | Falta `countQuery` | Define explícitamente `countQuery = "..."` en `@Query`. |
| `ORDER BY` falla en desempate | Solo ordenaste por el primer criterio | Añade el criterio de desempate separado por coma: `ORDER BY a ASC, b ASC`. |
