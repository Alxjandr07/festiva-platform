// Lo que usan los dos apartados: crear elementos, pedir datos, guardar el registro y saber cómo está cada pieza.

export const $ = id => document.getElementById(id);

// Los datos se insertan siempre como texto, nunca como HTML.
export function crear(etiqueta, clase = '', ...hijos) {
  const e = document.createElement(etiqueta);
  if (clase) e.className = clase;
  e.append(...hijos.filter(h => h !== null && h !== undefined));
  return e;
}
export const sello = (clase, texto) => crear('span', 'sello ' + clase, texto);
export const selloOrigen = cache => sello(cache, cache === 'HIT' ? 'HIT · Redis' : 'MISS · PostgreSQL');
export const dinero = centavos => new Intl.NumberFormat('es-EC', { style: 'currency', currency: 'USD' }).format(centavos / 100);
export const ms = n => n.toLocaleString('es-EC', { maximumFractionDigits: n < 10 ? 2 : 0 }) + ' ms';
export const hora = fecha => new Date(fecha).toLocaleTimeString('es-EC', { hour12: false });

export const PIEZAS = {
  'api-gateway': { nombre: 'Gateway', color: 'var(--p-gateway)' },
  'identity-service': { nombre: 'Clientes', color: 'var(--p-clientes)' },
  'payment-service': { nombre: 'Facturación', color: 'var(--p-facturas)' },
  postgres: { nombre: 'PostgreSQL', color: 'var(--p-postgres)' },
  redis: { nombre: 'Redis', color: 'var(--p-redis)' }
};

// --- Registro en este navegador ---
const MAXIMO = 200;
const GUARDADO = 'festiva.acciones';

function leerGuardado() {
  try { return JSON.parse(localStorage.getItem(GUARDADO)) || []; } catch { return []; }
}
function guardar() {
  try { localStorage.setItem(GUARDADO, JSON.stringify(registro.acciones)); } catch { /* sin espacio: queda en memoria */ }
}
export const registro = { acciones: leerGuardado(), piezas: {} };
const oyentes = [];
export const alCambiar = f => oyentes.push(f);
const avisar = nueva => oyentes.forEach(f => f(nueva));

export function vaciarRegistro() {
  registro.acciones = [];
  guardar();
  avisar(null);
}

// --- Solicitudes ---
/** tipo: lista, cliente, facturas, saldo, estado o pago. contexto: nombres para describir la acción. */
export async function pedir(tipo, ruta, contexto = {}, pago = null) {
  const inicio = performance.now();
  const accion = {
    id: Date.now().toString(36) + Math.random().toString(36).slice(2, 6), fecha: new Date().toISOString(),
    tipo, metodo: pago ? 'POST' : 'GET', ruta: '/api/v1' + ruta, contexto, codigo: 0, cache: '', origenes: null,
    servicioMs: null, totalMs: 0, pieza: 'api-gateway', error: 'No hay conexión con el gateway. ¿Está encendido?',
    clave: pago?.clave || '', enviado: pago?.cuerpo || '', recibido: ''
  };
  let datos = null;
  try {
    const r = await fetch(accion.ruta, {
      method: accion.metodo, cache: 'no-store', signal: AbortSignal.timeout(10000),
      ...(pago && { headers: { 'Content-Type': 'application/json', 'Idempotency-Key': pago.clave }, body: pago.cuerpo })
    });
    const texto = await r.text();
    try { datos = JSON.parse(texto); } catch { /* respuesta sin JSON, como un 429 */ }
    const tiempo = parseFloat(r.headers.get('X-Tiempo-Ms'));
    Object.assign(accion, {
      codigo: r.status, cache: r.headers.get('X-Cache') || '', origenes: datos?.origenes || null,
      servicioMs: Number.isNaN(tiempo) ? null : tiempo, pieza: datos?.pieza || '', recibido: texto.slice(0, 6000), error: ''
    });
    if (r.status === 429) accion.error = 'Demasiadas solicitudes seguidas. Espera un segundo y vuelve a intentar.';
    else if (!r.ok) accion.error = (datos?.mensaje || 'Ocurrió un error') + '.';
  } catch { /* sin respuesta: queda el error de conexión */ }
  accion.totalMs = performance.now() - inicio;

  observarPiezas(accion);
  registro.acciones = [accion, ...registro.acciones].slice(0, MAXIMO);
  guardar();
  avisar(accion);
  return { ...accion, datos };
}

// --- Estado de las piezas: solo lo que se puede deducir de cada respuesta ---
const ultimoMiss = new Map();

function observarPiezas(a) {
  const marcar = (pieza, estado) => { registro.piezas[pieza] = { estado, fecha: a.fecha }; };
  if (a.codigo === 0) return marcar('api-gateway', 'caida');
  marcar('api-gateway', 'bien');
  if (a.codigo === 429) return marcar('redis', 'bien');   // el límite se cuenta en Redis

  const servicio = a.tipo === 'lista' || a.tipo === 'cliente' ? 'identity-service' : 'payment-service';
  if (a.pieza !== servicio && a.codigo !== 500) marcar(servicio, 'bien');
  if (a.pieza) return marcar(a.pieza, 'caida');

  if (a.tipo === 'pago') {
    if ([200, 201, 404, 409, 422].includes(a.codigo)) marcar('redis', 'bien');
    if ([201, 404, 422].includes(a.codigo)) marcar('postgres', 'bien');
    if (a.codigo === 201) ['facturas', 'saldo'].forEach(p => ultimoMiss.delete(p + a.contexto.clienteId));
    return;
  }
  if (a.codigo !== 200) return;
  if (a.tipo === 'estado') marcar('identity-service', 'bien');

  const partes = a.origenes || { [a.tipo]: a.cache };
  let duda = false;
  for (const [parte, origen] of Object.entries(partes)) {
    const clave = parte + (parte === 'lista' ? a.contexto.ciudad : a.contexto.clienteId);
    if (origen === 'HIT') { ultimoMiss.delete(clave); continue; }
    marcar('postgres', 'bien');
    // Dos MISS del mismo dato en menos de 50 s: la copia no se guardó, así que Redis parece desconectado.
    if (Date.now() - (ultimoMiss.get(clave) || 0) < 50000) duda = true;
    ultimoMiss.set(clave, Date.now());
  }
  if (Object.values(partes).includes('HIT')) marcar('redis', 'bien');
  else if (duda) marcar('redis', 'duda');
}
