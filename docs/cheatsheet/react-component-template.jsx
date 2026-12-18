// =============================================================================
// IMPORTS — BLOQUES 1-4 (REACT: HOOKS, CONTENEDOR, PRESENTACIONAL Y FORMULARIO)
// =============================================================================
import { useCallback, useEffect, useState } from "react";

// =============================================================================
// IMPORTS — BLOQUE 5 (TEST: REACT TESTING LIBRARY + VITEST / JEST)
// Nota Jest: elimina el import de "vitest" y sustituye `vi` por `jest`.
// =============================================================================
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";

/*
 * =============================================================================
 * PLANTILLA REACT + CUSTOM HOOK + TESTING LIBRARY (React 18+ / Vitest o Jest)
 * =============================================================================
 *
 * Cómo usar este archivo en el examen:
 *   1. Copia cada bloque a su fichero correspondiente:
 *        - BLOQUE 1 -> src/hooks/useFetchData.js
 *        - BLOQUE 2 -> src/components/LabStationList.jsx
 *        - BLOQUE 3 -> src/components/LabStationForm.jsx
 *        - BLOQUE 4 -> src/pages/LabStationsContainer.jsx
 *        - BLOQUE 5 -> src/pages/LabStationsContainer.test.jsx
 *   2. Renombra la URL `/api/v1/lab-stations`, los campos y las props según tu enunciado.
 *
 * Reglas clave de React para el examen:
 *   - `useEffect` NUNCA recibe directamente una función `async`: declara una función
 *     `async` interna e invócala dentro del efecto, usando `AbortController` en el cleanup.
 *   - `fetch()` solo rechaza por fallo de red, NO por HTTP 4xx/5xx: comprueba siempre `if (!response.ok)`.
 *   - Presentacional puro: sin `fetch`, sin estado de negocio; recibe datos y callbacks por `props`.
 *   - `.map()` en listas: usa SIEMPRE una `key` estable y única (`station.id`), nunca el índice del array.
 *   - Lifting state up: el contenedor posee el estado compartido (`stations`, `selectedId`) y baja
 *     tanto los datos como los callbacks (`onSelect`, `onDelete`, `onCreate`) a sus hijos.
 *   - Formulario controlado: cada `<input>` enlaza `value`/`checked` + `onChange`, y `onSubmit`
 *     llama siempre a `event.preventDefault()`.
 */

// =============================================================================
// BLOQUE 1: CUSTOM HOOK REUTILIZABLE (`useFetchData`)
// =============================================================================

export function useFetchData(url) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [reloadTick, setReloadTick] = useState(0);

  const refetch = useCallback(() => {
    setReloadTick((prev) => prev + 1);
  }, []);

  useEffect(() => {
    if (!url) {
      setLoading(false);
      return undefined;
    }

    const controller = new AbortController();

    async function load() {
      setLoading(true);
      setError(null);
      try {
        const response = await fetch(url, { signal: controller.signal });
        if (!response.ok) {
          throw new Error(`Error HTTP ${response.status} al cargar ${url}`);
        }
        const json = await response.json();
        setData(json);
      } catch (err) {
        if (err.name !== "AbortError") {
          setError(err.message || "Error inesperado al obtener los datos");
        }
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    load();

    return () => controller.abort();
  }, [url, reloadTick]);

  return { data, loading, error, refetch };
}

// =============================================================================
// BLOQUE 2: COMPONENTE PRESENTACIONAL PURO (`props`, `.map()` con `key` única)
// =============================================================================

export function LabStationList({ stations, selectedId, onSelect, onDelete }) {
  if (!stations || stations.length === 0) {
    return <p>No hay puestos de laboratorio disponibles.</p>;
  }

  return (
    <ul aria-label="Lista de puestos">
      {stations.map((station) => {
        const isSelected = station.id === selectedId;
        return (
          <li key={station.id} data-selected={isSelected ? "true" : "false"}>
            <span>
              <strong>{station.code}</strong> — {station.label} ({station.seatCapacity} plazas)
              {station.active ? " [Activo]" : " [Inactivo]"}
            </span>{" "}
            <button type="button" onClick={() => onSelect(station.id)}>
              {isSelected ? "Seleccionado" : "Seleccionar"}
            </button>{" "}
            <button type="button" onClick={() => onDelete(station.id)}>
              Eliminar
            </button>
          </li>
        );
      })}
    </ul>
  );
}

// =============================================================================
// BLOQUE 3: FORMULARIO CONTROLADO (`onChange`, `onSubmit` con `preventDefault`)
// =============================================================================

const INITIAL_FORM = {
  code: "",
  label: "",
  seatCapacity: "4",
  active: true,
};

export function LabStationForm({ onCreate, submitting = false }) {
  const [formValues, setFormValues] = useState(INITIAL_FORM);
  const [validationError, setValidationError] = useState(null);

  function handleChange(event) {
    const { name, value, type, checked } = event.target;
    setFormValues((prev) => ({
      ...prev,
      [name]: type === "checkbox" ? checked : value,
    }));
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setValidationError(null);

    const trimmedCode = formValues.code.trim();
    const trimmedLabel = formValues.label.trim();
    const parsedSeats = Number(formValues.seatCapacity);

    if (!trimmedCode || !trimmedLabel) {
      setValidationError("El código y la etiqueta son obligatorios.");
      return;
    }
    if (!Number.isInteger(parsedSeats) || parsedSeats < 1) {
      setValidationError("La capacidad debe ser un número entero mayor o igual que 1.");
      return;
    }

    const ok = await onCreate({
      code: trimmedCode,
      label: trimmedLabel,
      seatCapacity: parsedSeats,
      active: formValues.active,
    });

    if (ok !== false) {
      setFormValues(INITIAL_FORM);
    }
  }

  return (
    <form onSubmit={handleSubmit} aria-label="Formulario de puesto">
      {validationError && <p role="alert">{validationError}</p>}

      <div>
        <label htmlFor="station-code">Código</label>
        <input
          id="station-code"
          name="code"
          type="text"
          value={formValues.code}
          onChange={handleChange}
          placeholder="LAB-A1"
        />
      </div>

      <div>
        <label htmlFor="station-label">Etiqueta</label>
        <input
          id="station-label"
          name="label"
          type="text"
          value={formValues.label}
          onChange={handleChange}
          placeholder="Banco de redes"
        />
      </div>

      <div>
        <label htmlFor="station-seats">Plazas</label>
        <input
          id="station-seats"
          name="seatCapacity"
          type="number"
          min="1"
          max="64"
          value={formValues.seatCapacity}
          onChange={handleChange}
        />
      </div>

      <div>
        <label htmlFor="station-active">
          <input
            id="station-active"
            name="active"
            type="checkbox"
            checked={formValues.active}
            onChange={handleChange}
          />
          Activo
        </label>
      </div>

      <button type="submit" disabled={submitting}>
        {submitting ? "Guardando..." : "Crear puesto"}
      </button>
    </form>
  );
}

// =============================================================================
// BLOQUE 4: COMPONENTE CONTENEDOR
// (`useState`, `useEffect` `async/await` + `fetch`, `loading`/`error`, lifting state up)
// =============================================================================

const API_URL = "/api/v1/lab-stations";

export function LabStationsContainer() {
  // Estado elevado (lifted state) compartido entre lista, detalle seleccionado y formulario
  const [stations, setStations] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  /*
   * Alternativa con el Custom Hook del Bloque 1 (para vistas solo lectura o con refetch):
   *   const { data, loading, error, refetch } = useFetchData(API_URL);
   *   const stations = data ?? [];
   */
  useEffect(() => {
    const controller = new AbortController();

    async function fetchStations() {
      setLoading(true);
      setError(null);
      try {
        const response = await fetch(API_URL, { signal: controller.signal });
        if (!response.ok) {
          throw new Error(`No se pudieron cargar los puestos (HTTP ${response.status})`);
        }
        const data = await response.json();
        setStations(data);
      } catch (err) {
        if (err.name !== "AbortError") {
          setError(err.message || "Error de conexión con el servidor");
        }
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    fetchStations();

    return () => controller.abort();
  }, []);

  async function handleCreateStation(payload) {
    setSubmitting(true);
    setError(null);
    try {
      const response = await fetch(API_URL, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload),
      });
      if (!response.ok) {
        throw new Error(`Error al crear el puesto (HTTP ${response.status})`);
      }
      const created = await response.json();
      setStations((prev) => [...prev, created]);
      setSelectedId(created.id);
      return true;
    } catch (err) {
      setError(err.message || "No se pudo crear el puesto");
      return false;
    } finally {
      setSubmitting(false);
    }
  }

  async function handleDeleteStation(id) {
    setError(null);
    try {
      const response = await fetch(`${API_URL}/${id}`, { method: "DELETE" });
      if (!response.ok) {
        throw new Error(`Error al eliminar el puesto (HTTP ${response.status})`);
      }
      setStations((prev) => prev.filter((station) => station.id !== id));
      setSelectedId((prevSelected) => (prevSelected === id ? null : prevSelected));
    } catch (err) {
      setError(err.message || "No se pudo eliminar el puesto");
    }
  }

  const selectedStation = stations.find((station) => station.id === selectedId) ?? null;

  return (
    <section>
      <h1>Puestos de laboratorio</h1>

      {loading && <p role="status">Cargando puestos...</p>}
      {error && <p role="alert">{error}</p>}

      {!loading && (
        <>
          <LabStationForm onCreate={handleCreateStation} submitting={submitting} />

          <LabStationList
            stations={stations}
            selectedId={selectedId}
            onSelect={setSelectedId}
            onDelete={handleDeleteStation}
          />

          {selectedStation && (
            <aside aria-label="Puesto seleccionado">
              Seleccionado: {selectedStation.code} ({selectedStation.label})
            </aside>
          )}
        </>
      )}
    </section>
  );
}

// =============================================================================
// BLOQUE 5: TESTS CON REACT TESTING LIBRARY + VITEST / JEST
// (`render`, `screen`, `fireEvent`, `userEvent`, mock de `fetch`)
// =============================================================================

describe("LabStationList (componente presentacional)", () => {
  it("renderiza la lista recibida por props y dispara onSelect/onDelete con el id", () => {
    const stations = [
      { id: 1, code: "LAB-A1", label: "Banco de redes", seatCapacity: 8, active: true },
      { id: 2, code: "LAB-B2", label: "Puesto IoT", seatCapacity: 4, active: false },
    ];
    const onSelect = vi.fn();
    const onDelete = vi.fn();

    render(
      <LabStationList
        stations={stations}
        selectedId={null}
        onSelect={onSelect}
        onDelete={onDelete}
      />
    );

    expect(screen.getByText(/LAB-A1/)).toBeInTheDocument();
    expect(screen.getByText(/LAB-B2/)).toBeInTheDocument();

    // Ejemplo con fireEvent (sincrónico)
    fireEvent.click(screen.getAllByRole("button", { name: /seleccionar/i })[0]);
    expect(onSelect).toHaveBeenCalledWith(1);

    fireEvent.click(screen.getAllByRole("button", { name: /eliminar/i })[1]);
    expect(onDelete).toHaveBeenCalledWith(2);
  });
});

describe("LabStationForm (formulario controlado)", () => {
  it("valida campos vacíos y envía payload correcto cuando el usuario rellena el formulario", async () => {
    const user = userEvent.setup();
    const onCreate = vi.fn().mockResolvedValue(true);

    render(<LabStationForm onCreate={onCreate} />);

    // Envío vacío -> muestra alerta y NO llama a onCreate
    await user.click(screen.getByRole("button", { name: /crear puesto/i }));
    expect(screen.getByRole("alert")).toHaveTextContent(/obligatorios/i);
    expect(onCreate).not.toHaveBeenCalled();

    // Rellenar campos controlados con userEvent
    await user.type(screen.getByLabelText(/código/i), "LAB-C3");
    await user.type(screen.getByLabelText(/etiqueta/i), "Estación Robótica");
    await user.clear(screen.getByLabelText(/plazas/i));
    await user.type(screen.getByLabelText(/plazas/i), "10");

    await user.click(screen.getByRole("button", { name: /crear puesto/i }));

    await waitFor(() => {
      expect(onCreate).toHaveBeenCalledWith({
        code: "LAB-C3",
        label: "Estación Robótica",
        seatCapacity: 10,
        active: true,
      });
    });

    // Tras envío exitoso, el formulario controlado se reinicia
    expect(screen.getByLabelText(/código/i)).toHaveValue("");
  });
});

describe("LabStationsContainer (contenedor + fetch + lifting state up)", () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("muestra loading, carga puestos desde fetch y permite crear uno nuevo", async () => {
    const user = userEvent.setup();
    const fetchMock = vi
      .spyOn(globalThis, "fetch")
      // 1ª llamada: GET inicial
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => [
          { id: 10, code: "LAB-A1", label: "Banco de redes", seatCapacity: 8, active: true },
        ],
      })
      // 2ª llamada: POST al enviar el formulario
      .mockResolvedValueOnce({
        ok: true,
        status: 201,
        json: async () => ({
          id: 11,
          code: "LAB-D4",
          label: "Laboratorio GPU",
          seatCapacity: 6,
          active: true,
        }),
      });

    render(<LabStationsContainer />);

    // Estado inicial de carga
    expect(screen.getByRole("status")).toHaveTextContent(/cargando/i);

    // Esperar a que desaparezca loading y aparezca el elemento cargado
    expect(await screen.findByText(/LAB-A1/)).toBeInTheDocument();

    // Crear un nuevo puesto mediante el formulario controlado
    await user.type(screen.getByLabelText(/código/i), "LAB-D4");
    await user.type(screen.getByLabelText(/etiqueta/i), "Laboratorio GPU");
    await user.clear(screen.getByLabelText(/plazas/i));
    await user.type(screen.getByLabelText(/plazas/i), "6");
    await user.click(screen.getByRole("button", { name: /crear puesto/i }));

    // Estado elevado actualizado: aparece en la lista y en el panel seleccionado
    expect(await screen.findByText(/Laboratorio GPU/)).toBeInTheDocument();
    expect(screen.getByLabelText("Puesto seleccionado")).toHaveTextContent("LAB-D4");
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it("muestra mensaje de error cuando fetch responde con fallo HTTP", async () => {
    vi.spyOn(globalThis, "fetch").mockResolvedValueOnce({
      ok: false,
      status: 500,
      json: async () => ({}),
    });

    render(<LabStationsContainer />);

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent(/HTTP 500/i);
  });
});
