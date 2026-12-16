// Explica una acción: título, qué significa y los pasos por cada pieza.
// Se reconstruye con lo que dice la respuesta (código, X-Cache, origenes y pieza) y el funcionamiento conocido del sistema.
import { dinero } from './comun.js';

const IDENTITY = 'identity-service';
const PAYMENT = 'payment-service';

const PARTES = {
  lista: { servicio: IDENTITY, que: 'la lista de clientes', tabla: 'la tabla cliente', dura: '2 minutos', clave: c => 'cache:clientes:' + (c.ciudad ? c.ciudad.toLowerCase() : '_TODAS') },
  cliente: { servicio: IDENTITY, que: 'los datos del cliente', tabla: 'la tabla cliente', dura: '10 minutos', clave: c => 'cache:cliente:' + c.clienteId },
  facturas: { servicio: PAYMENT, que: 'las facturas', tabla: 'las tablas factura y pago', dura: '5 minutos', clave: c => 'cache:facturas:' + c.clienteId },
  saldo: { servicio: PAYMENT, que: 'el saldo', tabla: 'las tablas factura y pago', dura: '1 minuto', clave: c => 'cache:saldo:' + c.clienteId }
};

const de = que => que.startsWith('el ') ? 'del ' + que.slice(3) : 'de ' + que;

const CODIGOS = {
  0: 'Sin respuesta', 200: 'Correcto', 201: 'Creado: el pago quedó registrado', 400: 'Solicitud mal formada', 404: 'No existe',
  409: 'La clave ya se usó con otros datos', 422: 'No cumple una regla del negocio', 429: 'Demasiadas solicitudes',
  500: 'Error interno', 503: 'Falta una pieza'
};
export const significadoCodigo = codigo => CODIGOS[codigo] || 'Otro resultado';
export const servicioDe = a => PARTES[a.tipo]?.servicio || PAYMENT;

/** Claves de Redis que usa la acción y cuánto duran. */
export function clavesDe(a) {
  if (a.tipo === 'pago') return [['idem:' + a.clave, '24 horas']];
  const partes = a.tipo === 'estado' ? ['cliente', 'facturas', 'saldo'] : [a.tipo];
  return partes.map(p => [PARTES[p].clave(a.contexto), PARTES[p].dura]);
}

export function titulo(a) {
  const { nombre, ciudad, numero, monto } = a.contexto;
  switch (a.tipo) {
    case 'lista': return ciudad ? `Lista de clientes de ${ciudad}` : 'Lista de todos los clientes';
    case 'cliente': return `Datos de ${nombre}`;
    case 'facturas': return `Facturas de ${nombre}`;
    case 'saldo': return `Saldo de ${nombre}`;
    case 'estado': return `Estado de cuenta de ${nombre}`;
    default: return `Pago de ${dinero(monto)} de ${nombre}, factura ${numero}`;
  }
}

/** Resultado corto: clase de color y texto. */
export function resultado(a) {
  if (a.codigo === 0) return ['FALLO', 'Sin conexión'];
  if (a.pieza) return ['FALLO', 'Falta ' + a.pieza];
  if (a.codigo === 429) return ['FALLO', 'Límite superado'];
  if (a.codigo >= 400) return ['FALLO', 'Rechazado'];
  if (a.tipo === 'pago') return a.codigo === 201 ? ['HIT', 'Pagado'] : ['NEUTRO', 'Repetido'];
  if (a.origenes && new Set(Object.values(a.origenes)).size > 1) return ['NEUTRO', 'Redis y PostgreSQL'];
  return a.cache === 'HIT' ? ['HIT', 'HIT · Redis'] : ['MISS', 'MISS · PostgreSQL'];
}

export function significado(a) {
  if (a.codigo === 0) return 'El navegador no recibió respuesta del gateway. Como es la única entrada, sin él no se puede pedir nada, aunque los servicios sigan encendidos por dentro.';
  if (a.codigo === 429) return 'El gateway frenó la solicitud antes de llegar a los servicios. Acepta 10 por segundo desde cada computadora, con picos de 20.';
  if (a.pieza === IDENTITY && a.tipo === 'estado') return 'Facturación necesitaba pedirle el cliente al microservicio de clientes y no hubo comunicación. Por eso el estado de cuenta falla completo. Las facturas y el saldo no dependen de él.';
  if (a.pieza === IDENTITY) return 'El gateway no pudo comunicarse con el microservicio de clientes. Las facturas, el saldo y los pagos no dependen de él.';
  if (a.pieza === PAYMENT) return 'El gateway no pudo comunicarse con el microservicio de facturación. Los datos de los clientes no dependen de él.';
  if (a.pieza === 'postgres') return a.tipo === 'pago'
    ? 'PostgreSQL no respondió, así que el pago no se registró.'
    : 'La respuesta necesitaba la base de datos y PostgreSQL no respondió. Solo se puede ver lo que todavía tenga copia en Redis.';
  if (a.pieza === 'redis') return 'El pago se rechazó y no se cobró nada. Sin Redis no se podría borrar la copia vieja del saldo, y después se mostraría un valor equivocado.';
  if (a.codigo >= 500) return `Hubo un error dentro del sistema. ${a.error}`;
  if (a.codigo >= 400) return `El sistema está funcionando, pero no aceptó la solicitud. ${a.error}`;
  if (a.tipo === 'pago') return a.codigo === 201
    ? 'El pago se guardó una sola vez. Se borraron las copias de facturas y saldo, así que la próxima consulta leerá los valores nuevos en PostgreSQL.'
    : 'Esta clave de pago ya se había usado. El servicio devolvió el pago original y no cobró otra vez: así se evita el doble clic.';
  if (a.tipo === 'estado') {
    const desde = Object.values(a.origenes || {}).filter(o => o === 'HIT').length;
    return `Dos microservicios colaboraron: facturación puso las facturas y el saldo, y le pidió el cliente al otro por HTTP. Partes que vinieron de Redis: ${desde}. De PostgreSQL: ${3 - desde}.`;
  }
  const { que } = PARTES[a.tipo];
  return a.cache === 'HIT'
    ? `Redis ya tenía una copia ${de(que)}, así que no hizo falta leer la base.`
    : `Redis no entregó una copia ${de(que)}, así que se leyó PostgreSQL. Si se repite pronto, debería venir de Redis.`;
}

/** Lista de { pieza, texto, fallo } en el orden en que ocurrió. */
export function pasos(a) {
  const lista = [];
  const paso = (pieza, texto, fallo = false) => lista.push({ pieza, texto, fallo });
  const servicio = servicioDe(a);

  paso('navegador', `Envió ${a.metodo} ${a.ruta}`);
  if (a.codigo === 0) {
    paso('api-gateway', 'No respondió.', true);
  } else if (a.codigo === 429) {
    paso('api-gateway', 'Contó las solicitudes de esta computadora y rechazó esta por pasar el límite.', true);
  } else {
    paso('api-gateway', `Revisó el límite de solicitudes y, según la ruta, la envió a ${servicio}.`);
    if (a.pieza === servicio) paso(servicio, 'No hubo comunicación. El gateway respondió con el error 503.', true);
    else if (a.tipo === 'pago') pasosPago(a, paso);
    else if (a.tipo === 'estado') pasosEstado(a, paso);
    else pasosConsulta(a, servicio, paso);
  }
  return lista;
}

function pasosConsulta(a, servicio, paso) {
  if (a.codigo !== 200 && a.pieza !== 'postgres') { paso(servicio, a.error, true); return; }
  paso(servicio, `Recibió el pedido y buscó primero ${PARTES[a.tipo].que} en Redis.`);
  leerParte(a, a.tipo, a.cache, paso);
  if (a.codigo === 200) paso(servicio, a.cache === 'HIT' ? 'Respondió con la copia.' : 'Respondió con los datos de la base.');
}

function pasosEstado(a, paso) {
  paso(PAYMENT, 'Recibió el pedido. Como no guarda clientes, le pidió los datos a identity-service por HTTP.');
  if (a.pieza === IDENTITY) { paso(IDENTITY, 'No hubo comunicación. Facturación dejó de esperar y respondió con el error 503.', true); return; }
  if (a.pieza === 'postgres') { paso('postgres', 'No respondió, y al menos una de las partes no tenía copia en Redis.', true); return; }
  if (a.codigo !== 200) { paso(PAYMENT, a.error, true); return; }
  paso(IDENTITY, a.origenes?.cliente === 'HIT'
    ? 'Devolvió el cliente con la copia que tenía en Redis.'
    : 'Devolvió el cliente después de leer la tabla cliente en PostgreSQL.');
  for (const parte of ['facturas', 'saldo']) leerParte(a, parte, a.origenes?.[parte], paso);
  paso(PAYMENT, 'Juntó las tres partes en una sola respuesta.');
}

function leerParte(a, parte, origen, paso) {
  const { que, tabla, dura, clave } = PARTES[parte];
  if (origen === 'HIT') {
    paso('redis', `Entregó la copia ${de(que)} guardada en ${clave(a.contexto)}. No se usó PostgreSQL.`);
    return;
  }
  paso('redis', `No entregó una copia ${de(que)}: todavía no existía, ya venció o Redis no respondió.`);
  if (a.pieza === 'postgres') { paso('postgres', 'No respondió. El servicio dejó de esperar y devolvió el error 503.', true); return; }
  paso('postgres', `Entregó ${que} desde ${tabla}.`);
  paso('redis', `Si está disponible, guarda una copia durante ${dura}.`);
}

function pasosPago(a, paso) {
  paso(PAYMENT, 'Recibió el pago con su Idempotency-Key, la clave que identifica este cobro.');
  if (a.pieza === 'redis') { paso('redis', 'No respondió. El pago se canceló y no se cobró nada.', true); return; }
  if (a.codigo === 200) { paso(PAYMENT, 'Encontró que la clave ya se había usado. Devolvió el pago original y no cobró otra vez.'); return; }
  if ([400, 409].includes(a.codigo)) { paso(PAYMENT, a.error, true); return; }
  paso('redis', 'No conocía la clave: es un pago nuevo.');
  if (a.pieza === 'postgres') { paso('postgres', 'No respondió. El pago no se registró.', true); return; }
  if (a.codigo !== 201) { paso(PAYMENT, `Revisó la factura en PostgreSQL y no aceptó el pago. ${a.error}`, true); return; }
  paso('postgres', 'Bloqueó la factura para que nadie más la pague a la vez, revisó el saldo, guardó el pago y actualizó el estado.');
  paso('redis', 'Borró las copias de facturas y saldo de este cliente.');
  paso(PAYMENT, 'Confirmó el pago y le pidió a Redis recordar la clave durante 24 horas.');
}
