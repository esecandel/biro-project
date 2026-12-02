# Modelo `widmark-linear-1`

## Base y fuentes

La relación entre dosis, volumen de distribución y concentración, así como la densidad del etanol de 0,789 g/ml, se apoyan en la [propuesta OSAC 2020-S-0003 de abril de 2022, publicada por NIST](https://www.nist.gov/system/files/documents/2022/05/02/OSAC%202020-S-0003_Guidelines%20for%20Performing%20Alcohol%20Calculations%20in%20Forensic%20Tox_REGISTRY%20VERSION.pdf), secciones 4 y 5. Es una propuesta técnica, no una certificación de la aplicación. Describe variabilidad individual y rangos de distribución y eliminación; no prescribe el simulador que usamos.

[NIAAA: Alcohol Metabolism](https://www.niaaa.nih.gov/publications/alcohol-metabolism) explica la variación del metabolismo y la influencia de otros factores. [Searle, Alcohol calculations and their uncertainty (2015)](https://pmc.ncbi.nlm.nih.gov/articles/PMC4361698/) analiza la incertidumbre de los cálculos de Widmark. La aplicación no calcula esa incertidumbre ni presenta confianza estadística.

## Decisiones de simulación

Elegimos Vd = 0,68 L/kg (masculino) y 0,55 L/kg (femenino) como valores predeterminados de aproximación, no como medidas de la persona ni valores obligatorios de las fuentes. Peso × Vd es el volumen aparente de distribución. Estos coeficientes constantes no modelan edad, altura, composición corporal individual ni diversidad fisiológica. Por eso no se solicitan datos adicionales sin un uso matemático.

Elegimos eliminación β = 0,15 g/L/h. Es un supuesto fijo de simulación; no se estima a partir del perfil. No significa que la eliminación de un usuario sea realmente esa.

La absorción uniforme durante 60 minutos desde el inicio registrado es una **aproximación de ingeniería**, no una ecuación clínica validada ni una afirmación de que toda bebida se absorbe en una hora. Incluye de forma simplificada el tiempo de consumo y de absorción: no se solicita una duración adicional. No representa comida, vaciado gástrico, primer paso, enfermedades ni medicamentos.

## Ecuaciones y unidades

Para cada bebida i:

```text
Aᵢ [g] = volumenᵢ [ml] × graduaciónᵢ / 100 × 0,789 [g/ml]
Pᵢ [g/L] = Aᵢ / (peso [kg] × Vd [L/kg])
qᵢ [g/L/h] = Pᵢ / 1 h, durante [inicioᵢ, inicioᵢ + 60 min)
```

Se ordenan todos los comienzos y finales de absorción, incluyendo el estado residual. Dentro de cada intervalo la tasa conjunta Q = Σqᵢ es constante:

```text
C_siguiente = max(0, C_actual + (Q − β) × Δt_horas)
```

Se aplica eliminación **una vez al conjunto**, sin restarla a cada bebida ni acumular «crédito» de eliminación cuando C = 0. La integración es exacta para este modelo lineal por tramos; no depende de la frecuencia de actualización de la pantalla. Puede subir tras terminar el consumo registrado mientras siga entrando alcohol según la aproximación.

El motor usa Double sin redondear; la interfaz muestra dos decimales en g/L. Ni esos decimales ni un resultado visual de cero implican exactitud fisiológica. No hay conversión a aire espirado.

## Ejemplo reproducible

70 kg, coeficiente 0,68 L/kg, cerveza de 330 ml al 5 %, inicio t = 0, sin residual previo:

```text
A = 330 × 0,05 × 0,789 = 13,0185 g
P = 13,0185 / (70 × 0,68) = 0,2734978991596639 g/L
C(0 min)   = 0
C(30 min)  = (P − 0,15) × 0,5 = 0,06174894957983195 g/L
C(60 min)  = P − 0,15 = 0,1234978991596639 g/L
C(90 min)  = C(60 min) − 0,15 × 0,5 = 0,0484978991596639 g/L
C(120 min) = 0 por límite inferior
```

Con dos cervezas simultáneas: C(60 min) = 2P − 0,15, **no** 2(P − 0,15). Las pruebas comprueban ambos casos y la equivalencia matemática del arrastre entre sesiones.

## Presentación

Verde: [0, amarillo); amarillo: [amarillo, naranja); naranja: [naranja, rojo); rojo: [rojo, ∞). Los valores iniciales 0,2 / 0,5 / 0,8 g/L son ajustes visuales arbitrarios y editables. La etiqueta textual evita depender únicamente del color. No representan seguridad, diagnóstico ni legislación.

La proyección supone que no se añaden más bebidas. La curva reconstruida y su pico son estimaciones del modelo, no observaciones. No se ofrece una hora para conducir ni un indicador de aptitud.

## Agua y comida (versión 1.1)

Se registran como contexto de la sesión, separados de los consumos alcohólicos. El agua no añade ni resta etanol al modelo. No se aplica una reducción automática al anotar agua o comida.

La comida puede ralentizar la absorción; comer no acelera la eliminación del alcohol que ya se ha absorbido. Véase la explicación de absorción y metabolismo en la [guía de formación de NHTSA](https://www.nhtsa.gov/sites/nhtsa.gov/files/2023-03/15911-SFST_Instructor_Guide_2023-tag.pdf). No podemos inferir una nueva curva fisiológica a partir de una descripción de comida: esta versión conserva su aproximación de 60 minutos y presenta esos registros sin modificarla.

## Cruces de nivel

Los avisos se calculan resolviendo los cruces ascendentes de los umbrales en cada tramo lineal del modelo. El tiempo se redondea hacia arriba al milisegundo para no adelantar el cruce. Se conserva un punto de evaluación en disco para no repetir avisos al recrear el proceso. Si Android entrega tarde una alarma, se recuperan los cruces ascendentes pendientes, incluso si el nivel ya bajó; el texto indica la hora y el umbral alcanzado, sin afirmar que sea el nivel actual. Activar avisos o cambiar consumos/umbrales inicia una nueva referencia sin recuperar cruces anteriores.
