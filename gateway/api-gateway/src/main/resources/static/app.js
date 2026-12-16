// Une los dos apartados y la guirnalda que muestra cómo está cada pieza.
import { $, crear, hora, PIEZAS, registro, alCambiar } from './comun.js';
import { iniciarCuentas, mostrarUltima } from './cuentas.js';
import { iniciarActividad, pintarActividad } from './actividad.js';

const TEXTO = { bien: 'Respondió', caida: 'Sin comunicación', duda: 'No guarda copias' };

function pintarPiezas(nueva) {
  $('piezas').replaceChildren(...Object.entries(PIEZAS).map(([id, pieza]) => {
    const visto = registro.piezas[id];
    const li = crear('li', visto ? visto.estado : 'sin-datos', crear('span', 'banderin'),
      crear('div', '', crear('b', '', pieza.nombre), crear('small', '', visto ? `${TEXTO[visto.estado]} ${hora(visto.fecha)}` : 'Sin usar todavía')));
    if (nueva && visto?.estado === 'bien' && visto.fecha === nueva.fecha) li.classList.add('mueve');
    li.style.setProperty('--color', pieza.color);
    return li;
  }));
  $('cuantas').textContent = registro.acciones.length || '';
}

function mostrarApartado() {
  const [apartado, id] = location.hash.slice(1).split('/');
  const enActividad = apartado === 'actividad';
  $('vista-cuentas').hidden = enActividad;
  $('vista-actividad').hidden = !enActividad;
  document.querySelectorAll('[data-apartado]').forEach(a => {
    if ((a.dataset.apartado === 'actividad') === enActividad) a.setAttribute('aria-current', 'page');
    else a.removeAttribute('aria-current');
  });
  document.title = (enActividad ? 'Actividad' : 'Cuentas') + ' · Festiva';
  if (!id) scrollTo(0, 0);
  if (!enActividad) return;
  pintarActividad(id);
  if (id && innerWidth <= 960) $('accion').scrollIntoView();
}

alCambiar(nueva => {
  pintarPiezas(nueva);
  mostrarUltima(nueva);
  if (!$('vista-actividad').hidden) pintarActividad();
});
addEventListener('hashchange', mostrarApartado);

pintarPiezas();
iniciarActividad();
iniciarCuentas();
mostrarApartado();
