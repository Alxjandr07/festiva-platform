// Apartado Cuentas: lista de clientes, estado de cuenta y pagos.
import { $, crear, sello, selloOrigen, dinero, ms, pedir } from './comun.js';
import { titulo, resultado } from './recorrido.js';

const ESTADOS = { EMITIDA: ['NEUTRO', 'Emitida'], PAGADA_PARCIAL: ['MISS', 'Pagada en parte'], PAGADA: ['HIT', 'Pagada'], ANULADA: ['NEUTRO', 'Anulada'] };
let clientes = [];
let elegido = null;
let facturaPagar = null;   // factura abierta en la ventana de pago
let enCurso = null;        // pago sin respuesta definitiva: conserva su clave para reintentar

const aviso = (id, texto, clase = 'error', ...extra) => $(id).replaceChildren(...(texto ? [crear('p', 'aviso ' + clase, texto, ...extra)] : []));
const origen = (id, cache) => $(id).replaceChildren(...(cache ? [selloOrigen(cache)] : []));
const mensaje = r => r.error + (r.pieza && r.codigo ? ` Falta ${r.pieza}.` : '');
const contexto = (c, extra = {}) => ({ clienteId: c.id, nombre: `${c.nombres} ${c.apellidos}`, ...extra });
const sinTildes = t => t.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
const fecha = iso => { const [a, m, d] = iso.split('-').map(Number); return new Date(a, m - 1, d); };
const fechaCorta = iso => fecha(iso).toLocaleDateString('es-EC', { day: 'numeric', month: 'short', year: 'numeric' });

function crearBoton(texto, alPulsar) {
  const b = crear('button', '', texto);
  b.type = 'button';
  b.onclick = alPulsar;
  return b;
}

// --- Lista ---
async function consultarLista() {
  const ciudad = $('ciudad').value;
  $('clientes').classList.add('cargando');
  const r = await pedir('lista', '/clientes' + (ciudad ? '?ciudad=' + encodeURIComponent(ciudad) : ''), { ciudad });
  if (ciudad !== $('ciudad').value) return;   // mientras tanto se eligió otra
  $('clientes').classList.remove('cargando');
  origen('origen-lista', r.cache);
  aviso('error-lista', mensaje(r));
  if (r.error) return;   // se conserva la lista anterior para seguir usando lo demás
  clientes = r.datos;
  pintarLista();
}

function pintarLista() {
  const texto = sinTildes($('nombre').value.trim());
  const visibles = clientes.filter(c => sinTildes(`${c.nombres} ${c.apellidos}`).includes(texto));
  $('clientes').replaceChildren(...visibles.map(c => {
    const boton = crearBoton('', () => elegir(c));
    boton.append(crear('span', 'iniciales', c.nombres[0] + c.apellidos[0]),
      crear('span', '', `${c.nombres} ${c.apellidos}`, crear('small', '', c.ciudad + (c.estado === 'INACTIVO' ? ' · Inactivo' : ''))));
    boton.dataset.id = c.id;
    boton.setAttribute('aria-pressed', elegido?.id === c.id);
    return crear('li', '', boton);
  }));
  if (clientes.length && !visibles.length) $('clientes').append(crear('li', 'suave', 'Nadie en la lista tiene ese nombre.'));
}

function elegir(cliente) {
  elegido = cliente;
  document.querySelectorAll('#clientes button').forEach(b => b.setAttribute('aria-pressed', b.dataset.id === cliente.id));
  $('bienvenida').hidden = true;
  $('detalle').hidden = false;
  $('elegido').textContent = `${cliente.nombres} ${cliente.apellidos}`;
  aviso('resultado-pago', '');
  ver('estado');
  if (innerWidth <= 960) $('detalle').scrollIntoView();
}

// --- Estado de cuenta ---
function limpiar() {
  aviso('resultado-pago', '');
  ['cliente', 'saldo', 'facturas'].forEach(p => $(p).replaceChildren(crear('p', 'suave', 'Sin consultar')));
  ['saldo', 'facturas'].forEach(p => origen('origen-' + p));
}

const pintar = {
  cliente(c, cache) {
    const datos = [c.correo, c.telefono || 'sin teléfono', c.ciudad, c.estado === 'ACTIVO' ? 'Activo' : 'Inactivo'];
    $('cliente').replaceChildren(datos.join(' · '), ' ', selloOrigen(cache));
  },

  saldo(s, cache) {
    origen('origen-saldo', cache);
    const dato = (t, v) => crear('div', '', crear('dt', '', t), crear('dd', '', dinero(v)));
    const debe = crear('div', 'debe', crear('small', '', s.saldoCentavos ? 'Debe' : 'No debe nada'), dinero(s.saldoCentavos));
    $('saldo').replaceChildren(crear('div', 'deuda', debe, crear('dl', '', dato('Facturado', s.facturadoCentavos), dato('Pagado', s.pagadoCentavos))));
    if (!s.facturadoCentavos) return;
    const pagado = Math.floor(s.pagadoCentavos / s.facturadoCentavos * 100);
    const avance = crear('div', 'avance', crear('i'));
    avance.firstChild.style.width = pagado + '%';
    avance.setAttribute('role', 'img');
    avance.setAttribute('aria-label', `Pagado: ${pagado} por ciento`);
    $('saldo').append(avance);
  },

  facturas(facturas, cache) {
    origen('origen-facturas', cache);
    if (!facturas.length) { $('facturas').replaceChildren(crear('p', 'suave', 'Este cliente no tiene facturas.')); return; }
    const hoy = new Date().setHours(0, 0, 0, 0);
    const titulos = [['Factura'], ['Vence'], ['Total', 'num'], ['Pagado', 'num'], ['Saldo', 'num'], ['Estado'], ['']];
    const filas = facturas.map(f => {
      const debe = f.estado !== 'ANULADA' && f.saldoCentavos > 0;
      const vencida = debe && fecha(f.venceEn) < hoy;
      const boton = debe ? crearBoton('Pagar', () => abrirPago(f)) : null;
      boton?.setAttribute('aria-label', 'Pagar la factura ' + f.numero);
      return crear('tr', f.estado === 'ANULADA' ? 'anulada' : '',
        crear('td', '', f.concepto, crear('small', '', f.numero)),
        crear('td', 'fecha', fechaCorta(f.venceEn), vencida ? crear('small', 'vencida', 'Vencida') : null),
        crear('td', 'num', dinero(f.totalCentavos)), crear('td', 'num', dinero(f.pagadoCentavos)), crear('td', 'num', dinero(f.saldoCentavos)),
        crear('td', '', sello(...ESTADOS[f.estado])), crear('td', '', boton));
    });
    $('facturas').replaceChildren(crear('table', '',
      crear('thead', '', crear('tr', '', ...titulos.map(([t, c]) => crear('th', c, t)))), crear('tbody', '', ...filas)));
  }
};

async function ver(que) {
  const cliente = elegido;
  // Se limpia antes de pedir: si esto tarda, no borra lo que se consulte mientras tanto.
  if (que === 'estado') { limpiar(); aviso('error-estado', 'Consultando…', 'NEUTRO'); }
  const ruta = `/clientes/${cliente.id}` + { estado: '/estado-cuenta', cliente: '', facturas: '/facturas', saldo: '/saldo' }[que];
  const r = await pedir(que, ruta, contexto(cliente));
  if (cliente !== elegido) return;   // mientras tanto se eligió a otro
  if (que === 'estado') {
    aviso('error-estado', r.error && mensaje(r) + ' Prueba los otros botones: lo que no depende de esa pieza sigue funcionando.');
    if (!r.error) for (const p of ['cliente', 'saldo', 'facturas']) pintar[p](r.datos[p], r.datos.origenes[p]);
  } else if (r.error) {
    if (que !== 'cliente') origen('origen-' + que);
    aviso(que, mensaje(r));
  } else {
    pintar[que](r.datos, r.cache);
  }
}

// --- Pagos ---
// "20,50" → 2050, sin pasar por decimales. Devuelve null si no es un monto válido.
function aCentavos(texto) {
  const partes = /^(\d{1,9})(?:[.,](\d{1,2}))?$/.exec(texto.trim());
  const centavos = partes ? Number(partes[1] + (partes[2] || '').padEnd(2, '0')) : 0;
  return centavos > 0 ? centavos : null;
}
const aTexto = centavos => `${Math.floor(centavos / 100)},${String(centavos % 100).padStart(2, '0')}`;
const nuevaClave = () => 'web-' + Array.from(crypto.getRandomValues(new Uint8Array(16)), b => b.toString(16).padStart(2, '0')).join('');

function abrirPago(factura) {
  facturaPagar = factura;
  $('pago-factura').textContent = `${factura.concepto}, factura ${factura.numero}. Debe ${dinero(factura.saldoCentavos)}.`;
  $('monto').value = '';
  aviso('error-pago', '');
  const atajos = [['Todo', factura.saldoCentavos], ['La mitad', Math.ceil(factura.saldoCentavos / 2)], ['$20', 2000]];
  $('atajos').replaceChildren(...atajos.filter(([, monto]) => monto <= factura.saldoCentavos)
    .map(([texto, monto]) => crearBoton(texto, () => { $('monto').value = aTexto(monto); })));
  $('ventana-pago').showModal();
}

async function enviarPago(pago) {
  $('pagar').disabled = true;
  const r = await pedir('pago', '/pagos', contexto(pago.cliente, { numero: pago.numero, monto: pago.monto }), pago);
  $('pagar').disabled = false;

  if (r.codigo === 200 || r.codigo === 201) {
    enCurso = null;
    $('ventana-pago').close();
    if (pago.cliente !== elegido) return;
    const repetir = crearBoton('Repetir el último', () => { repetir.disabled = true; enviarPago(pago); });
    repetir.title = 'Simula un doble clic: envía otra vez este pago con la misma clave';
    aviso('resultado-pago', r.codigo === 201 ? `Pago de ${dinero(pago.monto)} registrado.` : 'Ese pago ya estaba registrado: no se cobró otra vez.', 'bien', repetir);
    await Promise.all([ver('facturas'), ver('saldo')]);
    return;
  }
  // Sin respuesta, 429 o 503: se puede reintentar, así que se conserva la clave.
  if (![0, 429, 500, 503].includes(r.codigo)) enCurso = null;
  aviso($('ventana-pago').open ? 'error-pago' : 'resultado-pago', r.codigo === 0
    ? 'No llegó respuesta. Vuelve a intentar: se usará la misma clave y no se cobrará dos veces.'
    : 'Pago no registrado. ' + mensaje(r));
}

function alEnviarPago(evento) {
  evento.preventDefault();
  const monto = aCentavos($('monto').value);
  if (!monto) { aviso('error-pago', 'Escribe un monto mayor que cero, con dos decimales como máximo. Ejemplo: 20,50'); return; }
  aviso('error-pago', '');
  const cuerpo = JSON.stringify({ facturaId: facturaPagar.id, montoCentavos: monto, metodo: $('metodo').value });
  if (enCurso?.cuerpo !== cuerpo) enCurso = { clave: nuevaClave(), cuerpo, monto, numero: facturaPagar.numero, cliente: elegido };
  enviarPago(enCurso);
}

/** Resumen de la última acción, con enlace a su detalle en Actividad. */
export function mostrarUltima(a) {
  $('ultima').hidden = !a;
  if (!a) return;
  $('ultima-titulo').textContent = titulo(a);
  $('ultima-resumen').textContent = `${resultado(a)[1]}, en ${ms(a.totalMs)}`;
  $('ultima-enlace').href = '#actividad/' + a.id;
}

export function iniciarCuentas() {
  $('nombre').oninput = pintarLista;
  $('buscar').onclick = consultarLista;
  $('ciudad').onchange = consultarLista;
  $('cancelar').onclick = () => $('ventana-pago').close();
  $('pago').onsubmit = alEnviarPago;
  document.querySelectorAll('[data-ver]').forEach(b => { b.onclick = () => ver(b.dataset.ver); });
  consultarLista();
}
