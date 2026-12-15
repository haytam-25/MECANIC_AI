# Catálogo de motores del mercado español

El selector consulta un índice en memoria para Audi, BMW, Citroën, Dacia, Fiat, Ford, Honda, Hyundai, Kia, Mazda, Mercedes-Benz, MG, Nissan, Opel, Peugeot, Renault, SEAT, Toyota y Volkswagen. El backend carga el archivo al arrancar. Para el resto de marcas consulta primero PostgreSQL y pide sugerencias a Gemini cuando falta la combinación. La lista local funciona también en modo demo.

Los años son inclusivos y corresponden al periodo comercial de la fuente. En fuentes fiscales, un periodo puede abarcar varios acabados y una misma potencia puede aparecer redondeada de forma distinta. Una combinación cubierta tiene al menos una versión documentada. Cada unidad concreta se identifica mediante su documentación. En 2026 hay motores para 6417 de las 6783 combinaciones de marca, modelo y año de estas 19 marcas. Fiat cubre las 391 combinaciones de sus 28 modelos.

## Selección por modelo y año

El catálogo incluye hasta seis motores por año y hasta dos versiones de la misma denominación. El orden de las filas de `engines.json` marca la prioridad del selector. Una versión puede tener intervalos consecutivos si cambia de posición, código o fuente. El archivo `enginesComplete.json` se conserva como referencia histórica y el selector solo lee `engines.json`.

La frecuencia es una estimación a partir de los acabados distintos en las tablas fiscales. Estas fuentes no cuentan matriculaciones por motor. La selección reduce el peso de los acabados antiguos, prioriza algunos motores conocidos y favorece la variedad de familias y combustibles. Descarta opciones marginales, agrupa potencias casi idénticas y conserva las siglas comerciales cuando están documentadas. Si solo se conoce la cilindrada, muestra los litros con un decimal. Siempre se puede escribir una motorización distinta.

Las marcas locales, incluida Fiat, se resuelven sin consultas a Gemini ni a la caché de PostgreSQL, incluso si falta un año. Para las demás marcas el límite también es de seis. Las respuestas antiguas de la caché conservan su orden anterior hasta que se renueven.

## Procedencia

Cada intervalo de `engines.json` lleva los identificadores o enlaces de sus fuentes. La potencia se expresa en CV. Se usa la potencia comercial y se normalizan algunos redondeos. Para los vehículos con batería utiliza la capacidad cuando figura en la denominación. Los periodos abiertos se acotan al ejercicio de referencia.

| Identificador | Datos |
| --- | --- |
| BOE-2025-26357 | Denominación, periodo comercial, cilindrada, combustible y CV del anexo I. [Ejercicio 2026](https://www.boe.es/buscar/doc.php?id=BOE-A-2025-26357) |
| BOE-2018-17664 | Versiones históricas y sus periodos comerciales. [Orden HAC/1375/2018](https://www.boe.es/buscar/doc.php?id=BOE-A-2018-17664) |
| BOE-2008-20536 | Versiones históricas con periodo y potencia identificables. [Orden EHA/3697/2008](https://www.boe.es/buscar/doc.php?id=BOE-A-2008-20536) |
| BOC-2024-4403 | Vehículos comerciales con periodo, cilindrada, carburante y potencia explícitos. [Boletín Oficial de Canarias](https://sede.gobiernodecanarias.org/boc/boc-a-2024-259-4403.pdf) |
| MANN-2024 | Aplicaciones y periodos de motores de Fiat en el catálogo MANN-FILTER enlazado debajo. |
| Fichas complementarias | Enlaces por modelo y versión en el campo `sources` de `engines.json`. |

Los códigos de Audi y Volkswagen y las familias de motor de BMW proceden del cruce de modelo, denominación, potencia, combustible y año con el catálogo de aplicaciones. Se omite el código cuando el cruce deja varios candidatos. Estos códigos identifican aplicaciones compatibles y la documentación del vehículo permite confirmar la unidad. [MANN-FILTER 2024–2026](https://www.mann-filter.com/content/dam/mann-filter/communication-media/brochures-catalogs/mann-filter-catalog-cars-transporters-2024-26-interactive.pdf)

Para separar generaciones se han contrastado los periodos del [Golf IV](https://www.volkswagen-newsroom.com/en/vehicle-data-golf-4-profile-19478), [Golf V](https://www.volkswagen-newsroom.com/en/vehicle-data-golf-5-profile-19481), [Golf VI](https://www.volkswagen-newsroom.com/en/vehicle-data-golf-6-profile-19485) y [Golf VII](https://www.volkswagen-newsroom.com/en/engine-versions-golf-7-profile-20040). Otras referencias son las versiones del [Fiat 500](https://www.km77.com/coches/fiat/500/2010/datos), el [Fiat Panda](https://www.km77.com/coches/fiat/panda/2012/estandar/datos), el [Dacia Duster](https://media.dacia.com/wp-content/uploads/2024/06/563a1c992799d561971a11032a7dd683.pdf#page=4) y los periodos del [Scudo y el Talento](https://ftptic.audatex.es/AudatexDocBase/Actual/lista.pdf#page=7). Las fichas complementarias incluyen aplicaciones europeas cuando faltan datos en las tablas españolas.

## Actualización del catálogo

Para actualizar las motorizaciones, edita [engines.json](../backend/src/main/resources/catalog/engines.json) con los identificadores de marca y modelo que usa el selector. Respeta los años de [vehicles.json](../backend/src/main/resources/catalog/vehicles.json), el orden de prioridad y el límite de seis opciones por año. El backend carga los cambios al reiniciarse.

Al añadir una marca a `engines.json`, el selector deja de consultar la caché y Gemini para **todos** sus modelos y años.
Revisa los huecos antes de publicarla. En cada intervalo comprueba la denominación comercial, el combustible,
la potencia y las fuentes. Para actualizar los datos basta con editar el JSON, sin ejecutar un generador Python.

Desde `MecanicAI/backend/`, ejecuta `./mvnw -Dtest=LocalEngineCatalogTest,EngineParsingTest test`.
Las pruebas comprueban, entre otros casos, la cobertura de los 28 modelos de Fiat hasta 2026 y que las marcas
locales evitan llamadas externas incluso cuando faltan datos. Al ampliar el año de referencia, actualiza también
la prueba de cobertura y los recuentos de esta guía.
