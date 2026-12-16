# Festiva en tres máquinas virtuales

Esta versión reparte las mismas piezas en tres máquinas. La versión con Docker en una sola computadora
(`infra/docker-compose.yml`) no cambia: se puede usar una u otra.

| Máquina | Qué corre | IP | RAM | CPU |
|---|---|---|---|---|
| `festiva-datos` | PostgreSQL | 192.168.56.10 | 2048 MB | 1 |
| `festiva-cache` | Redis | 192.168.56.20 | 1024 MB | 1 |
| `festiva-servicios` | Gateway, identity-service y payment-service | 192.168.56.50 | 3072 MB | 1 |

```text
Windows (navegador) ──→ servicios (gateway :8080 → clientes y facturación)
                             ├──→ datos (PostgreSQL :5433)
                             └──→ cache (Redis :6379)
Red solo-anfitrión de VirtualBox: 192.168.56.0/24
```

Se prepara **una** máquina completa y luego se clona, para no instalar Ubuntu tres veces.
Con 16 GB de RAM conviene cerrar Docker Desktop mientras las tres estén encendidas.

## 1. Crear la máquina base en VirtualBox

1. **Nueva**. Nombre: `festiva-datos`. Imagen ISO: `ubuntu-26.04.1-live-server-amd64.iso`.
2. No usar la instalación desatendida: desmarcar esa opción.
3. Memoria 4096 MB, **1 CPU** y disco de 25 GB (solo ocupa lo que se usa). Con 2 CPU, en una PC que también
   tiene Docker Desktop, la máquina se congelaba por momentos.
4. Antes de encenderla, en **Configuración > Red**:
   - **Adaptador 1**: NAT (da Internet).
   - **Adaptador 2**: habilitarlo y elegir **Adaptador solo-anfitrión**, `VirtualBox Host-Only Ethernet Adapter`.

## 2. Instalar Ubuntu

Encender la máquina y aceptar lo que viene por defecto, salvo esto:

- Nombre del servidor: `festiva-base`. Elegir un usuario y una contraseña que recuerden.
- Marcar **Install OpenSSH server**.
- No elegir ningún paquete adicional (snap).

Al terminar, reiniciar e iniciar sesión.

## 3. Preparar Docker y el proyecto

Dentro de la máquina:

```bash
sudo apt update && sudo apt install -y git docker.io docker-compose-v2 docker-buildx
sudo usermod -aG docker $USER
git clone https://github.com/Alxjandr07/festiva-platform.git
cd festiva-platform/infra
cp .env.example .env
nano .env
```

En `nano`, cambiar las cuatro contraseñas usando solo letras y números. Guardar con `Ctrl+O`, `Enter` y salir
con `Ctrl+X`. Se hace **antes** de clonar para que las tres máquinas tengan las mismas contraseñas.

Apagar la máquina:

```bash
sudo poweroff
```

## 4. Clonar

En VirtualBox, clic derecho en `festiva-datos` > **Clonar**, dos veces:

- Nombres: `festiva-cache` y `festiva-servicios`.
- Tipo: **Clonación completa**.
- Direcciones MAC: **Generar nuevas direcciones MAC para todos los adaptadores de red**.

Ajustar la RAM y las CPU de cada una según la tabla del inicio.

## 5. Dar a cada máquina su papel

Encender las tres. En la ventana de cada una, iniciar sesión y ejecutar el comando que le toca:

| Máquina | Comando, desde `~/festiva-platform/infra` |
|---|---|
| `festiva-datos` | `sudo bash vm-configurar.sh datos` |
| `festiva-cache` | `sudo bash vm-configurar.sh cache` |
| `festiva-servicios` | `sudo bash vm-configurar.sh servicios` |

El comando pone el nombre, la IP fija y el archivo de Compose. Después, reiniciar cada una con `sudo reboot`.

Comprobar desde PowerShell en Windows:

```powershell
ping 192.168.56.10
```

```powershell
ping 192.168.56.20
```

```powershell
ping 192.168.56.50
```

Desde aquí se puede entrar por SSH y pegar los comandos, cambiando `usuario`:

```powershell
ssh usuario@192.168.56.10
```

## 6. Encender Festiva

En cada máquina, en este orden: datos, cache y servicios.

```bash
cd ~/festiva-platform/infra
docker compose up -d --wait
```

En `festiva-servicios` la primera vez tarda varios minutos, porque descarga y compila los tres programas.

Abrir en Windows: <http://192.168.56.50:8080>. Los servicios tardan unos 2 minutos en estar listos con 1 CPU, y la
primera consulta es lenta. Si `--wait` termina con `unhealthy`, esperar un minuto y revisar con `docker compose ps`.

Desde entonces, al encender las máquinas Festiva arranca sola, en cualquier orden.

### Encender y apagar las tres desde Windows

Desde `festiva-platform`. El primero espera a que los servicios respondan y abre la página; suele tardar unos 5 minutos:

```powershell
powershell -ExecutionPolicy Bypass -File infra\vm.ps1 encender
```

```powershell
powershell -ExecutionPolicy Bypass -File infra\vm.ps1 apagar
```

Si se abre la página antes de tiempo, muestra que no hay comunicación con los microservicios: todavía están arrancando.

## 7. Demostrar las fallas

Cortar la red de una máquina es como quitarle el cable: sigue encendida, pero nadie puede hablarle. En la
ventana de la máquina: **Dispositivos > Red** y desmarcar la conexión del **Adaptador 2**. También desde
PowerShell:

```powershell
& "C:\Program Files\Oracle\VirtualBox\VBoxManage.exe" controlvm festiva-cache setlinkstate2 off
```

```powershell
& "C:\Program Files\Oracle\VirtualBox\VBoxManage.exe" controlvm festiva-cache setlinkstate2 on
```

| Se corta | Qué se ve |
|---|---|
| `festiva-cache` | Las consultas siguen, siempre con `MISS`, en 1 o 2 segundos. Los pagos se rechazan y el error nombra a `redis` |
| `festiva-datos` | Responde solo lo que está en caché. Lo demás da `503` en 2 segundos y nombra a `postgres` |
| `festiva-servicios` | No abre nada: ahí están el gateway y los dos microservicios |

Para cortar **solo el microservicio de clientes**, dentro de `festiva-servicios`:

```bash
docker network disconnect festiva_festiva-net festiva-identity-service-1
```

Estado de cuenta muestra «No hay comunicación con el microservicio de clientes»; facturas y saldo siguen.
Para devolverla sin reiniciar el servicio:

```bash
docker network connect --alias identity-service festiva_festiva-net festiva-identity-service-1
```

`docker compose up -d` también la devuelve, pero reinicia el servicio y aquí tarda más de un minuto y medio.

## Resultados medidos en las máquinas reales (2026-12-16)

VirtualBox 7.2 con Ubuntu 26.04.1 y 1 CPU por máquina, las tres encendidas a la vez.

| Prueba | Resultado |
|---|---|
| Arranque de los microservicios | Unos 3 minutos; las primeras consultas pueden fallar por tiempo |
| Consultas en caché, ya caliente | `200` en menos de 0,5 s |
| Pago y su repetición | `201` y luego `200`, sin cobrar dos veces |
| Caché sin red | Consultas `200` en 1,1 a 2,3 s; pago `503` en 1,5 s o menos; se recuperó en 15 s |
| Datos sin red | En caché `200`; lo demás `503` en 2,2 s; se recuperó en 8 s |
| Solo clientes sin comunicación | Estado de cuenta `503` en 3,1 s; facturas y saldo `200` |

## Resultados medidos en una simulación (2026-12-15)

Se probó con tres máquinas simuladas: cada una con su propio Docker y su IP.

| Prueba | Resultado |
|---|---|
| Consultas y pagos con todo encendido | Bien: `MISS`, luego `HIT`, y la repetición no cobra dos veces |
| Caché sin red | Consultas `200` en 1 a 2,1 s; pago `503` en 1,1 s; se recuperó en 14 s |
| Datos sin red | En caché `200`; lo demás `503` en 2,1 s; se recuperó en 1 s |
| Solo clientes sin comunicación | Estado de cuenta `503` en 3,0 s; facturas y saldo `200` |
| Servicios encendida antes que las otras | Se recuperó en 15 s al encender datos y cache |

## Problemas frecuentes

| Problema | Solución |
|---|---|
| `No existe el adaptador enp0s8` | Falta habilitar el Adaptador 2 en VirtualBox (paso 1) |
| `permission denied` al usar docker | Cerrar sesión y volver a entrar, o reiniciar la máquina |
| `password authentication failed` en los servicios | Las contraseñas de `.env` no son iguales en las tres máquinas |
| `no configuration file provided` | No se está en `~/festiva-platform/infra` |
| El ping no responde | Revisar que el Adaptador 2 sea solo-anfitrión y que la máquina se haya reiniciado después del paso 5 |
| La red de VirtualBox no es `192.168.56.x` | Agregar la correcta: `sudo RED=192.168.99 bash vm-configurar.sh datos` |
| Todo va muy lento | VirtualBox comparte la virtualización de Windows con Docker Desktop y WSL. Usar 1 CPU por máquina y cerrar Docker Desktop |
| Se cambió el código | En `festiva-servicios`: `git pull` y `docker compose up -d --build --wait` |
