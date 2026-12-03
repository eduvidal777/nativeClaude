import React, { useCallback, useEffect, useState } from "react";
import {
  AuthenticatedTemplate,
  UnauthenticatedTemplate,
  useMsal,
} from "@azure/msal-react";
import { API_BASE_URL, loginRequest } from "./authConfig";
import { apiRequest, apiRequestSinToken } from "./apiClient";

const ESTADOS = [
  "CREADA",
  "ASIGNADA",
  "EN_PROCESO",
  "RESUELTA",
  "CERRADA",
  "CANCELADA",
];

function badgeEstado(estado) {
  switch (estado) {
    case "CREADA":
      return "bg-secondary";
    case "ASIGNADA":
      return "bg-info text-dark";
    case "EN_PROCESO":
      return "bg-primary";
    case "RESUELTA":
      return "bg-success";
    case "CERRADA":
      return "bg-dark";
    case "CANCELADA":
      return "bg-danger";
    default:
      return "bg-secondary";
  }
}

function Dashboard({ instance, account }) {
  const [tab, setTab] = useState("solicitudes");
  const [profile, setProfile] = useState(null);
  const [showClaims, setShowClaims] = useState(false);

  // Datos de negocio
  const [apiVersion, setApiVersion] = useState("v1");
  const [solicitudes, setSolicitudes] = useState([]);
  const [v2Meta, setV2Meta] = useState(null);
  const [categoriasLocales, setCategoriasLocales] = useState([]);
  const [catalogo, setCatalogo] = useState({ categorias: [], prioridades: [] });

  // Datos de seguimiento Kafka EP3
  const [seguimientos, setSeguimientos] = useState([]);
  const [historialEstados, setHistorialEstados] = useState([]);
  const [auditoriaPrioridades, setAuditoriaPrioridades] = useState([]);
  const [filtroEventId, setFiltroEventId] = useState("");

  // Formularios
  const [solForm, setSolForm] = useState({
    titulo: "",
    descripcion: "",
    categoriaId: "",
    prioridad: "ALTA",
  });
  const [catForm, setCatForm] = useState({ nombre: "", descripcion: "" });
  const [prioEdit, setPrioEdit] = useState({});

  // Mensajes de feedback y trazabilidad
  const [mensaje, setMensaje] = useState(null);
  const [errorMsg, setErrorMsg] = useState(null);
  const [sinTokenRes, setSinTokenRes] = useState(null);

  const roles = (
    profile?.roles ||
    account?.idTokenClaims?.roles ||
    []
  ).map((r) => r.toUpperCase());

  const esAdmin = roles.some((r) => r.includes("ADMINISTRADOR"));
  const esOperador = roles.some((r) => r.includes("OPERADOR")) || esAdmin;

  const notifyOk = (texto, extra = null) => {
    setErrorMsg(null);
    setMensaje({ texto, extra });
  };

  const notifyErr = (err) => {
    setMensaje(null);
    setErrorMsg(err?.message || String(err));
  };

  const cargarBase = useCallback(async () => {
    try {
      const [me, catData, catLocales] = await Promise.all([
        apiRequest(instance, account, "GET", "/v1/me"),
        apiRequest(instance, account, "GET", "/v1/catalogo"),
        apiRequest(instance, account, "GET", "/v1/solicitudes/categorias-locales"),
      ]);
      setProfile(me);
      setCatalogo(catData || { categorias: [], prioridades: [] });
      setCategoriasLocales(catLocales || []);
    } catch (err) {
      notifyErr(err);
    }
  }, [instance, account]);

  const cargarSolicitudes = useCallback(async () => {
    try {
      const base = esOperador ? "solicitudes" : "solicitudes/mias";
      const path = `/${apiVersion}/${base}`;
      const res = await apiRequest(instance, account, "GET", path);
      if (apiVersion === "v2") {
        setV2Meta({
          apiVersion: res.apiVersion,
          total: res.total,
          atencionPreferenteCount: res.atencionPreferenteCount,
          resumenPorEstado: res.resumenPorEstado,
          generatedAtUtc: res.generatedAtUtc,
        });
        setSolicitudes(res.solicitudes || []);
      } else {
        setV2Meta(null);
        setSolicitudes(Array.isArray(res) ? res : []);
      }
    } catch (err) {
      notifyErr(err);
    }
  }, [instance, account, apiVersion, esOperador]);

  const cargarKafkaVistas = useCallback(async () => {
    if (!esOperador) return;
    try {
      const qs = filtroEventId.trim()
        ? `?eventId=${encodeURIComponent(filtroEventId.trim())}`
        : "";
      const [seg, hist, aud] = await Promise.all([
        apiRequest(instance, account, "GET", `/v1/solicitudes/seguimiento${qs}`),
        apiRequest(instance, account, "GET", `/v1/solicitudes/historial-estados${qs}`),
        apiRequest(instance, account, "GET", `/v1/catalogo/auditoria-prioridades${qs}`),
      ]);
      setSeguimientos(seg || []);
      setHistorialEstados(hist || []);
      setAuditoriaPrioridades(aud || []);
    } catch (err) {
      notifyErr(err);
    }
  }, [instance, account, esOperador, filtroEventId]);

  useEffect(() => {
    cargarBase();
  }, [cargarBase]);

  useEffect(() => {
    if (profile) {
      cargarSolicitudes();
    }
  }, [profile, cargarSolicitudes]);

  useEffect(() => {
    if (profile && tab === "kafka") {
      cargarKafkaVistas();
    }
  }, [profile, tab, cargarKafkaVistas]);

  const crearSolicitud = async (e) => {
    e.preventDefault();
    try {
      const payload = {
        titulo: solForm.titulo,
        descripcion: solForm.descripcion,
        categoriaId: Number(solForm.categoriaId),
        prioridad: solForm.prioridad,
      };
      const res = await apiRequest(instance, account, "POST", "/v1/solicitudes", payload);
      notifyOk(
        `Solicitud #${res.solicitud?.id} creada y evento publicado en Kafka`,
        `eventId=${res.eventId} | topic=${res.kafkaTopic} | partition=${res.kafkaPartition} | offset=${res.kafkaOffset}`
      );
      setSolForm({ titulo: "", descripcion: "", categoriaId: "", prioridad: "ALTA" });
      cargarSolicitudes();
    } catch (err) {
      notifyErr(err);
    }
  };

  const cambiarEstado = async (id, estadoNuevo) => {
    try {
      const res = await apiRequest(
        instance,
        account,
        "PATCH",
        `/v1/solicitudes/${id}/estado`,
        { estadoNuevo, notaAtencion: `Cambio a ${estadoNuevo} desde MesaTech Web` }
      );
      notifyOk(
        `Solicitud #${id} actualizada a ${estadoNuevo}`,
        `eventId=${res.eventId} | topic=${res.kafkaTopic} | partition=${res.kafkaPartition} | offset=${res.kafkaOffset}`
      );
      cargarSolicitudes();
    } catch (err) {
      notifyErr(err);
    }
  };

  const crearCategoria = async (e) => {
    e.preventDefault();
    try {
      const res = await apiRequest(instance, account, "POST", "/v1/catalogo/categorias", {
        nombre: catForm.nombre,
        descripcion: catForm.descripcion,
        activa: true,
      });
      notifyOk(
        `Categoría "${res.categoria?.nombre}" (id=${res.categoria?.id}) guardada en RDS Catálogo y publicada en RabbitMQ`,
        `eventId=${res.eventId}`
      );
      setCatForm({ nombre: "", descripcion: "" });
      await cargarBase();
    } catch (err) {
      notifyErr(err);
    }
  };

  const renombrarPrioridad = async (prio) => {
    const nuevoNombre = prioEdit[prio.id];
    if (!nuevoNombre) return;
    try {
      const res = await apiRequest(
        instance,
        account,
        "PUT",
        `/v1/catalogo/prioridades/${prio.id}`,
        {
          nombre: nuevoNombre,
          nivel: prio.nivel,
          descripcion: prio.descripcion,
          activa: prio.activa,
        }
      );
      notifyOk(
        `Prioridad #${prio.id} actualizada ("${prio.nombre}" -> "${nuevoNombre}")`,
        res.eventId
          ? `eventId=${res.eventId} | topic=${res.kafkaTopic} | partition=${res.kafkaPartition} | offset=${res.kafkaOffset}`
          : "Sin cambio de nombre (no se emitió evento)"
      );
      await cargarBase();
    } catch (err) {
      notifyErr(err);
    }
  };

  const probarSinToken = async () => {
    try {
      const r = await apiRequestSinToken("/v1/solicitudes");
      setSinTokenRes(`HTTP ${r.status} — ${r.body || "Rechazado por API Gateway / JWT Authorizer"}`);
    } catch (err) {
      setSinTokenRes(`Error de red/rechazo: ${err.message}`);
    }
  };

  const categoriasLocalIds = new Set(categoriasLocales.map((c) => c.categoriaId));

  return (
    <div className="container py-4">
      {/* Cabecera de sesión */}
      <div className="card shadow-sm mb-4">
        <div className="card-body d-flex flex-wrap justify-content-between align-items-center gap-3">
          <div>
            <h4 className="mb-1">MesaTech Cloud — EP3 (Entra ID + API GW + RabbitMQ + Kafka)</h4>
            <div className="text-muted small">
              <strong>Usuario:</strong> {account.name} ({account.username}) |{" "}
              <strong>OID:</strong> <code>{account.idTokenClaims?.oid}</code> |{" "}
              <strong>Roles:</strong>{" "}
              {roles.length > 0 ? roles.join(", ") : "Sin roles asignados"}
            </div>
            <div className="text-muted small">
              <strong>API Gateway:</strong> <code>{API_BASE_URL}</code>
            </div>
          </div>
          <div className="d-flex gap-2">
            <button
              className="btn btn-outline-secondary btn-sm"
              onClick={() => setShowClaims((v) => !v)}
            >
              {showClaims ? "Ocultar Claims" : "Ver Claims JWT"}
            </button>
            <button className="btn btn-outline-warning btn-sm" onClick={probarSinToken}>
              Probar API sin Token
            </button>
            <button
              className="btn btn-danger btn-sm"
              onClick={() => instance.logoutRedirect()}
            >
              Cerrar sesión
            </button>
          </div>
        </div>
        {showClaims && (
          <div className="card-footer bg-dark text-light">
            <pre className="mb-0 small" style={{ maxHeight: 200, overflow: "auto" }}>
              {JSON.stringify(
                { idTokenClaims: account.idTokenClaims, bffMe: profile },
                null,
                2
              )}
            </pre>
          </div>
        )}
      </div>

      {sinTokenRes && (
        <div className="alert alert-warning alert-dismissible">
          <strong>Prueba sin token (/v1/solicitudes):</strong> {sinTokenRes}
          <button
            type="button"
            className="btn-close"
            onClick={() => setSinTokenRes(null)}
          />
        </div>
      )}

      {mensaje && (
        <div className="alert alert-success alert-dismissible">
          <div>
            <strong>{mensaje.texto}</strong>
          </div>
          {mensaje.extra && (
            <div className="small mt-1">
              <code>{mensaje.extra}</code>
            </div>
          )}
          <button
            type="button"
            className="btn-close"
            onClick={() => setMensaje(null)}
          />
        </div>
      )}

      {errorMsg && (
        <div className="alert alert-danger alert-dismissible">
          <strong>Error:</strong> {errorMsg}
          <button
            type="button"
            className="btn-close"
            onClick={() => setErrorMsg(null)}
          />
        </div>
      )}

      {/* Navegación por pestañas */}
      <ul className="nav nav-tabs mb-4">
        <li className="nav-item">
          <button
            className={`nav-link ${tab === "solicitudes" ? "active" : ""}`}
            onClick={() => setTab("solicitudes")}
          >
            Solicitudes (v1 / v2)
          </button>
        </li>
        <li className="nav-item">
          <button
            className={`nav-link ${tab === "catalogo" ? "active" : ""}`}
            onClick={() => setTab("catalogo")}
          >
            Catálogo (RabbitMQ + Prioridades Kafka)
          </button>
        </li>
        {esOperador && (
          <li className="nav-item">
            <button
              className={`nav-link ${tab === "kafka" ? "active" : ""}`}
              onClick={() => setTab("kafka")}
            >
              Seguimiento Operativo Kafka (EP3)
            </button>
          </li>
        )}
      </ul>

      {/* TAB 1: SOLICITUDES */}
      {tab === "solicitudes" && (
        <div className="row g-4">
          <div className="col-lg-4">
            <div className="card shadow-sm">
              <div className="card-header d-flex justify-content-between align-items-center">
                <strong>Nueva Solicitud</strong>
                <button
                  className="btn btn-outline-primary btn-sm"
                  onClick={cargarBase}
                >
                  Refrescar categorías
                </button>
              </div>
              <div className="card-body">
                <p className="small text-muted">
                  Categorías sincronizadas vía RabbitMQ en RDS Solicitudes:{" "}
                  <span className="badge bg-success">{categoriasLocales.length}</span>{" "}
                  de {catalogo.categorias?.length || 0} en Catálogo.
                </p>
                <form onSubmit={crearSolicitud}>
                  <div className="mb-2">
                    <label className="form-label small">Título</label>
                    <input
                      className="form-control form-control-sm"
                      required
                      minLength={3}
                      value={solForm.titulo}
                      onChange={(e) =>
                        setSolForm({ ...solForm, titulo: e.target.value })
                      }
                    />
                  </div>
                  <div className="mb-2">
                    <label className="form-label small">Descripción</label>
                    <textarea
                      className="form-control form-control-sm"
                      required
                      minLength={5}
                      rows={2}
                      value={solForm.descripcion}
                      onChange={(e) =>
                        setSolForm({ ...solForm, descripcion: e.target.value })
                      }
                    />
                  </div>
                  <div className="mb-2">
                    <label className="form-label small">
                      Categoría (solo disponibles en copia local RabbitMQ)
                    </label>
                    <select
                      className="form-select form-select-sm"
                      required
                      value={solForm.categoriaId}
                      onChange={(e) =>
                        setSolForm({ ...solForm, categoriaId: e.target.value })
                      }
                    >
                      <option value="">-- Seleccionar categoría --</option>
                      {categoriasLocales.map((c) => (
                        <option key={c.categoriaId} value={c.categoriaId}>
                          [{c.categoriaId}] {c.nombre} (sincronizada)
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="mb-3">
                    <label className="form-label small">Prioridad</label>
                    <select
                      className="form-select form-select-sm"
                      value={solForm.prioridad}
                      onChange={(e) =>
                        setSolForm({ ...solForm, prioridad: e.target.value })
                      }
                    >
                      {(catalogo.prioridades?.length > 0
                        ? catalogo.prioridades
                        : [{ id: 1, nombre: "ALTA" }, { id: 2, nombre: "MEDIA" }, { id: 3, nombre: "BAJA" }]
                      ).map((p) => (
                        <option key={p.id} value={p.nombre}>
                          {p.nombre}
                        </option>
                      ))}
                    </select>
                  </div>
                  <button
                    className="btn btn-primary btn-sm w-100"
                    type="submit"
                    disabled={categoriasLocales.length === 0}
                  >
                    Crear Solicitud (Publica en Kafka)
                  </button>
                </form>
              </div>
            </div>
          </div>

          <div className="col-lg-8">
            <div className="card shadow-sm">
              <div className="card-header d-flex justify-content-between align-items-center">
                <strong>
                  {esOperador ? "Todas las Solicitudes" : "Mis Solicitudes"}
                </strong>
                <div className="btn-group btn-group-sm">
                  <button
                    className={`btn ${apiVersion === "v1" ? "btn-dark" : "btn-outline-dark"}`}
                    onClick={() => setApiVersion("v1")}
                  >
                    API v1
                  </button>
                  <button
                    className={`btn ${apiVersion === "v2" ? "btn-dark" : "btn-outline-dark"}`}
                    onClick={() => setApiVersion("v2")}
                  >
                    API v2 (Enriquecida)
                  </button>
                </div>
              </div>
              <div className="card-body">
                {v2Meta && (
                  <div className="alert alert-info py-2 small">
                    <strong>Contrato {v2Meta.apiVersion}:</strong> Total:{" "}
                    {v2Meta.total} | Atención preferente (ALTA):{" "}
                    {v2Meta.atencionPreferenteCount} | Resumen por estado:{" "}
                    <code>{JSON.stringify(v2Meta.resumenPorEstado)}</code>
                  </div>
                )}

                <div className="table-responsive">
                  <table className="table table-sm table-striped align-middle">
                    <thead>
                      <tr>
                        <th>ID</th>
                        <th>Título</th>
                        <th>Categoría</th>
                        <th>Prioridad</th>
                        <th>Estado</th>
                        {esOperador && <th>Cambiar estado</th>}
                      </tr>
                    </thead>
                    <tbody>
                      {solicitudes.map((s) => (
                        <tr key={s.id}>
                          <td>#{s.id}</td>
                          <td>
                            <div className="fw-semibold">{s.titulo}</div>
                            <div className="small text-muted">{s.descripcion}</div>
                          </td>
                          <td>
                            {s.categoriaNombre} (#{s.categoriaId})
                          </td>
                          <td>
                            <span
                              className={`badge ${
                                s.prioridad === "ALTA" ? "bg-danger" : "bg-secondary"
                              }`}
                            >
                              {s.prioridad}
                            </span>
                          </td>
                          <td>
                            <span className={`badge ${badgeEstado(s.estado)}`}>
                              {s.estado}
                            </span>
                          </td>
                          {esOperador && (
                            <td>
                              <select
                                className="form-select form-select-sm"
                                defaultValue=""
                                onChange={(e) => {
                                  if (e.target.value) {
                                    cambiarEstado(s.id, e.target.value);
                                    e.target.value = "";
                                  }
                                }}
                              >
                                <option value="">Mover a...</option>
                                {ESTADOS.map((est) => (
                                  <option key={est} value={est}>
                                    {est}
                                  </option>
                                ))}
                              </select>
                            </td>
                          )}
                        </tr>
                      ))}
                      {solicitudes.length === 0 && (
                        <tr>
                          <td colSpan={esOperador ? 6 : 5} className="text-center text-muted">
                            No hay solicitudes registradas aún.
                          </td>
                        </tr>
                      )}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* TAB 2: CATALOGO */}
      {tab === "catalogo" && (
        <div className="row g-4">
          <div className="col-md-6">
            <div className="card shadow-sm">
              <div className="card-header">
                <strong>Categorías (Publicación RabbitMQ → RDS Solicitudes)</strong>
              </div>
              <div className="card-body">
                {esAdmin && (
                  <form onSubmit={crearCategoria} className="mb-3">
                    <div className="row g-2">
                      <div className="col-5">
                        <input
                          className="form-control form-control-sm"
                          placeholder="Nombre categoría"
                          required
                          value={catForm.nombre}
                          onChange={(e) =>
                            setCatForm({ ...catForm, nombre: e.target.value })
                          }
                        />
                      </div>
                      <div className="col-5">
                        <input
                          className="form-control form-control-sm"
                          placeholder="Descripción"
                          value={catForm.descripcion}
                          onChange={(e) =>
                            setCatForm({ ...catForm, descripcion: e.target.value })
                          }
                        />
                      </div>
                      <div className="col-2">
                        <button className="btn btn-success btn-sm w-100" type="submit">
                          Crear
                        </button>
                      </div>
                    </div>
                  </form>
                )}
                <table className="table table-sm">
                  <thead>
                    <tr>
                      <th>ID</th>
                      <th>Nombre</th>
                      <th>Estado RabbitMQ</th>
                    </tr>
                  </thead>
                  <tbody>
                    {(catalogo.categorias || []).map((c) => (
                      <tr key={c.id}>
                        <td>{c.id}</td>
                        <td>{c.nombre}</td>
                        <td>
                          {categoriasLocalIds.has(c.id) ? (
                            <span className="badge bg-success">Disponible en Solicitudes</span>
                          ) : (
                            <span className="badge bg-warning text-dark">Pendiente sincronización</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </div>

          <div className="col-md-6">
            <div className="card shadow-sm">
              <div className="card-header">
                <strong>Prioridades (Renombrar publica evento Kafka Tópico 3)</strong>
              </div>
              <div className="card-body">
                <table className="table table-sm align-middle">
                  <thead>
                    <tr>
                      <th>ID</th>
                      <th>Nombre actual</th>
                      <th>Nivel</th>
                      {esAdmin && <th>Renombrar</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {(catalogo.prioridades || []).map((p) => (
                      <tr key={p.id}>
                        <td>{p.id}</td>
                        <td>
                          <code>{p.nombre}</code>
                        </td>
                        <td>{p.nivel}</td>
                        {esAdmin && (
                          <td>
                            <div className="input-group input-group-sm">
                              <input
                                className="form-control"
                                placeholder="Nuevo nombre"
                                value={prioEdit[p.id] ?? ""}
                                onChange={(e) =>
                                  setPrioEdit({ ...prioEdit, [p.id]: e.target.value })
                                }
                              />
                              <button
                                className="btn btn-primary"
                                onClick={() => renombrarPrioridad(p)}
                              >
                                Guardar
                              </button>
                            </div>
                          </td>
                        )}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* TAB 3: SEGUIMIENTO OPERATIVO KAFKA */}
      {tab === "kafka" && esOperador && (
        <div>
          <div className="card shadow-sm mb-3">
            <div className="card-body d-flex gap-2 align-items-center">
              <input
                className="form-control form-control-sm"
                placeholder="Filtrar por eventId para trazabilidad operativa..."
                value={filtroEventId}
                onChange={(e) => setFiltroEventId(e.target.value)}
              />
              <button className="btn btn-primary btn-sm" onClick={cargarKafkaVistas}>
                Buscar / Actualizar
              </button>
            </div>
          </div>

          <div className="card shadow-sm mb-3">
            <div className="card-header">
              <strong>Tópico 1 — Seguimiento de Solicitudes Creadas (RDS Solicitudes)</strong>
            </div>
            <div className="table-responsive">
              <table className="table table-sm mb-0">
                <thead>
                  <tr>
                    <th>eventId</th>
                    <th>Solicitud</th>
                    <th>Prioridad</th>
                    <th>Decisión</th>
                    <th>Partición / Offset</th>
                  </tr>
                </thead>
                <tbody>
                  {seguimientos.map((s) => (
                    <tr key={s.id}>
                      <td><code className="small">{s.eventId}</code></td>
                      <td>#{s.solicitudId}</td>
                      <td>{s.prioridad}</td>
                      <td>
                        <span className={`badge ${s.requiereAtencionPreferente ? "bg-danger" : "bg-secondary"}`}>
                          {s.tipoAtencion}
                        </span>
                      </td>
                      <td>p{s.particion} / off {s.offsetKafka}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          <div className="card shadow-sm mb-3">
            <div className="card-header">
              <strong>Tópico 2 — Historial de Cambios de Estado (RDS Solicitudes)</strong>
            </div>
            <div className="table-responsive">
              <table className="table table-sm mb-0">
                <thead>
                  <tr>
                    <th>eventId</th>
                    <th>Solicitud</th>
                    <th>Transición</th>
                    <th>Decisión</th>
                    <th>Partición / Offset</th>
                  </tr>
                </thead>
                <tbody>
                  {historialEstados.map((h) => (
                    <tr key={h.id}>
                      <td><code className="small">{h.eventId}</code></td>
                      <td>#{h.solicitudId}</td>
                      <td>{h.estadoAnterior} → {h.estadoNuevo}</td>
                      <td>
                        <span className={`badge ${h.salioDeAtencion ? "bg-success" : "bg-info text-dark"}`}>
                          {h.estadoSeguimiento}
                        </span>
                      </td>
                      <td>p{h.particion} / off {h.offsetKafka}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          <div className="card shadow-sm">
            <div className="card-header">
              <strong>Tópico 3 — Auditoría de Cambios de Prioridad (RDS Catálogo)</strong>
            </div>
            <div className="table-responsive">
              <table className="table table-sm mb-0">
                <thead>
                  <tr>
                    <th>eventId</th>
                    <th>Prioridad ID</th>
                    <th>Cambio</th>
                    <th>Clasificación</th>
                    <th>Partición / Offset</th>
                  </tr>
                </thead>
                <tbody>
                  {auditoriaPrioridades.map((a) => (
                    <tr key={a.id}>
                      <td><code className="small">{a.eventId}</code></td>
                      <td>#{a.prioridadId}</td>
                      <td>"{a.nombreAnterior}" → "{a.nombreNuevo}"</td>
                      <td>
                        <span className={`badge ${a.requiereRevision ? "bg-warning text-dark" : "bg-secondary"}`}>
                          {a.clasificacion}
                        </span>
                      </td>
                      <td>p{a.particion} / off {a.offsetKafka}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

export default function App() {
  const { instance, accounts } = useMsal();
  const activeAccount = instance.getActiveAccount() || accounts[0];

  const iniciarSesion = () => {
    instance.loginRedirect(loginRequest).catch((error) => console.error(error));
  };

  return (
    <>
      <UnauthenticatedTemplate>
        <div className="container py-5 text-center">
          <div className="card shadow-sm mx-auto" style={{ maxWidth: 480 }}>
            <div className="card-body p-4">
              <h2 className="mb-3">MesaTech Cloud</h2>
              <p className="text-muted">
                Plataforma cloud de soporte tecnológico protegida con Microsoft Entra ID.
              </p>
              <button className="btn btn-primary w-100" onClick={iniciarSesion}>
                Iniciar sesión con Microsoft Entra ID
              </button>
            </div>
          </div>
        </div>
      </UnauthenticatedTemplate>

      <AuthenticatedTemplate>
        {activeAccount && <Dashboard instance={instance} account={activeAccount} />}
      </AuthenticatedTemplate>
    </>
  );
}
