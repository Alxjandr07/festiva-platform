// Apartado Actividad: todas las acciones y el recorrido de la que se elija.
import { $, crear, sello, ms, hora, PIEZAS, registro, vaciarRegistro } from './comun.js';
import { titulo, resultado, significado, significadoCodigo, pasos, servicioDe, clavesDe } from './recorrido.js';

const conFallo = a => resultado(a)[0] === 'FALLO';
const origenes = a => a.origenes ? Object.values(a.origenes) : [a.cache];
const FILTROS = {
  'Todas': () => true,
  'Desde Redis': a => origenes(a).includes('HIT'),
  'Desde PostgreSQL': a => origenes(a).includes('MISS'),
  'Pagos': a => a.tipo === 'pago',
  'Con error': conFallo
};
let filtro = 'Todas';
let abierta = null;

export function pintarActividad(id = abierta) {
  const visibles = registro.acciones.filter(FILTROS[filtro]);
  const actual = registro.acciones.find(a => a.id === id) || visibles[0];
  abierta = actual?.id || null;

  pintarResumen();
  $('filtros').replaceChildren(...Object.keys(FILTROS).map(nombre => {
    const deEste = registro.acciones.filter(FILTROS[nombre]);
    const b = crear('button', '', `${nombre} (${deEste.length})`);
    b.type = 'button';
    b.setAttribute('aria-pressed', nombre === filtro);
    b.onclick = () => { filtro = nombre; pintarActividad(deEste[0]?.id); };
    return b;
  }));
  $('acciones').replaceChildren(...visibles.map(a => {
    const enlace = crear('a', '', crear('span', '', titulo(a)), sello(...resultado(a)), crear('small', '', `${hora(a.fecha)} · ${ms(a.totalMs)}`));
    enlace.href = '#actividad/' + a.id;
    if (a.id === abierta) enlace.setAttribute('aria-current', 'true');
    return crear('li', '', enlace);
  }));
  if (!visibles.length) {
    $('acciones').append(crear('li', 'vacio', registro.acciones.length ? 'No hay acciones de este tipo.' : 'Todavía no hay acciones. Consulta un cliente en Cuentas.'));
  }
  pintarAccion(actual);
  $('descargar').disabled = $('vaciar').disabled = !registro.acciones.length;
}

// --- Resumen ---
function mediana(valores) {
  const o = [...valores].sort((a, b) => a - b);
  const m = o.length >> 1;
  return o.length % 2 ? o[m] : (o[m - 1] + o[m]) / 2;
}

function pintarResumen() {
  const todas = registro.acciones;
  const conteo = (n, texto) => crear('div', '', crear('b', '', String(n)), texto);
  const tiempos = origen => todas.filter(a => a.tipo !== 'estado' && a.cache === origen && a.servicioMs !== null).map(a => a.servicioMs);
  const redis = tiempos('HIT');
  const base = tiempos('MISS');

  const comparacion = crear('div', 'panel', crear('h3', '', 'Tiempo dentro del servicio'));
  if (redis.length && base.length) {
    const [r, b] = [mediana(redis), mediana(base)];
    const barra = (clase, v) => { const i = crear('i', clase); i.style.width = v / Math.max(r, b) * 100 + '%'; return i; };
    comparacion.append(
      crear('div', 'barras', crear('span', '', 'Redis'), barra('r', r), crear('span', 'num', ms(r)), crear('span', '', 'PostgreSQL'), barra('b', b), crear('span', 'num', ms(b))),
      crear('p', 'nota', `Valor del medio entre las consultas simples: ${redis.length} desde Redis y ${base.length} desde PostgreSQL.`));
  } else {
    comparacion.append(crear('p', 'suave', 'Pide dos veces el mismo saldo para comparar PostgreSQL con Redis.'));
  }
  $('resumen').replaceChildren(crear('div', 'panel conteos', conteo(todas.length, todas.length === 1 ? 'acción' : 'acciones'),
    conteo(todas.filter(a => a.codigo === 201).length, 'pagos registrados'), conteo(todas.filter(conFallo).length, 'con error')), comparacion);
}

// --- Detalle de una acción ---
function bonito(texto) {
  try { return JSON.stringify(JSON.parse(texto), null, 2); } catch { return texto; }
}

function pintarAccion(a) {
  if (!a) { $('accion').replaceChildren(crear('p', 'suave', 'Aquí se muestra el recorrido de la acción que elijas.')); return; }
  const plegable = (nombre, contenido) => contenido ? crear('details', '', crear('summary', '', nombre), crear('pre', '', bonito(contenido))) : null;
  const dia = new Date(a.fecha).toLocaleDateString('es-EC', { day: 'numeric', month: 'long' });
  $('accion').replaceChildren(
    crear('h2', '', titulo(a)),
    crear('p', 'cuando', `${dia}, ${hora(a.fecha)} `, sello(...resultado(a))),
    crear('p', 'significa', significado(a)),
    crear('h3', '', 'Recorrido'), verRecorrido(a),
    crear('p', 'nota', 'Se reconstruye con los datos de la respuesta: código, X-Cache, orígenes y pieza que falta.'),
    crear('div', '', ...verTiempo(a)),
    crear('h3', '', 'Datos técnicos'), verFicha(a),
    crear('div', '', plegable('Lo que se envió', a.enviado), plegable('Lo que se recibió', a.recibido)));
}

function verRecorrido(a) {
  return crear('ol', 'pasos', ...pasos(a).map((p, i) => {
    const pieza = PIEZAS[p.pieza];
    const nombre = !pieza ? 'Navegador' : pieza.nombre + (p.pieza.endsWith('-service') ? ` (${p.pieza})` : '');
    const li = crear('li', p.fallo ? 'fallo' : '', crear('span', 'punto', String(i + 1)), crear('div', '', crear('b', '', nombre), crear('p', '', p.texto)));
    li.style.setProperty('--color', pieza?.color || 'var(--tinta)');
    return li;
  }));
}

function verTiempo(a) {
  if (a.servicioMs === null) return [];
  const otro = Math.max(0, a.totalMs - a.servicioMs);
  const parte = (clase, v) => { const i = crear('i', clase); i.style.flexGrow = v; return i; };
  return [crear('h3', '', 'En qué se fue el tiempo'), crear('div', 'reparto', parte('s', a.servicioMs), parte('o', otro)),
    crear('div', 'leyenda', crear('span', 's', `En ${servicioDe(a)}: ${ms(a.servicioMs)}`), crear('span', 'o', `Red, gateway y navegador: ${ms(otro)}`))];
}

function verFicha(a) {
  const ficha = crear('dl', 'ficha');
  const dato = (nombre, ...valores) => ficha.append(crear('dt', '', nombre), crear('dd', '', ...valores));
  dato('Solicitud', crear('code', '', `${a.metodo} ${a.ruta}`));
  dato('Respuesta', `${a.codigo || 'Ninguna'} · ${significadoCodigo(a.codigo)}`);
  dato('Servicio que atiende', servicioDe(a));
  dato('Tiempo total', ms(a.totalMs));
  if (a.origenes) dato('Origen de cada parte', ...Object.entries(a.origenes).flatMap(([parte, o]) => [parte + ' ', sello(o, o), ' ']));
  else if (a.cache) dato('Origen (X-Cache)', sello(a.cache, a.cache));
  if (a.pieza) dato('Pieza que falta', sello('FALLO', a.pieza));
  clavesDe(a).forEach(([clave, dura]) => dato('Clave en Redis', crear('code', '', clave), ` (dura ${dura})`));
  return ficha;
}

// --- Descarga ---
function descargar() {
  // Separado por ; y con BOM para que Excel en español lo abra bien. Se evita que un texto se tome como fórmula.
  const celda = v => { const t = String(v ?? ''); return '"' + (/^[=+\-@]/.test(t) ? "'" + t : t).replaceAll('"', '""') + '"'; };
  const numero = n => n === null ? '' : n.toFixed(2).replace('.', ',');
  const titulos = ['Fecha', 'Acción', 'Método', 'Ruta', 'Código', 'Resultado', 'Pieza que falta', 'Servicio (ms)', 'Total (ms)', 'Qué significa', 'Recorrido'];
  const filas = registro.acciones.map(a => [
    new Date(a.fecha).toLocaleString('es-EC', { hour12: false }), titulo(a), a.metodo, a.ruta, a.codigo, resultado(a)[1], a.pieza,
    numero(a.servicioMs), numero(a.totalMs), significado(a),
    pasos(a).map((p, i) => `${i + 1}. ${PIEZAS[p.pieza]?.nombre || 'Navegador'}: ${p.texto}`).join(' ')
  ]);
  const csv = [titulos, ...filas].map(f => f.map(celda).join(';')).join('\r\n');
  const enlace = crear('a');
  enlace.href = URL.createObjectURL(new Blob(['﻿' + csv], { type: 'text/csv;charset=utf-8' }));
  enlace.download = 'festiva-actividad.csv';
  enlace.click();
  setTimeout(() => URL.revokeObjectURL(enlace.href), 1000);
}

export function iniciarActividad() {
  $('descargar').onclick = descargar;
  $('vaciar').onclick = () => {
    if (confirm('¿Borrar todas las acciones guardadas en este navegador? Los pagos no se borran.')) vaciarRegistro();
  };
}
