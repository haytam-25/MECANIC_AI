import { useEffect, useRef, useState, type CSSProperties } from 'react'

import { fetchBrands, fetchModels } from '../../api/endpoints.ts'
import type { VehicleSpec } from '../../api/types.ts'
import { Icon } from '../../components/Icon.tsx'
import { engineLabel } from '../../lib/vehicle.ts'
import { BrandStep } from './BrandStep.tsx'
import { EngineStep, type EngineChoice } from './EngineStep.tsx'
import { ModelStep } from './ModelStep.tsx'
import { Loading } from './parts.tsx'
import { VehicleDetailsStep } from './VehicleDetailsStep.tsx'
import { ALL_YEARS, type PickedBrand, type PickedModel } from './selection.ts'
import { YearStep } from './YearStep.tsx'
import './wizard.css'

const STEPS = ['Marca', 'Modelo', 'Año', 'Motor', 'Datos'] as const

/** Último paso con matrícula y kilómetros. */
const DETAILS_STEP = STEPS.length - 1

interface VehicleWizardProps {
  /** Se llama con el coche completo; puede ser asíncrono (guardarlo en el garaje y abrirlo). */
  onComplete(vehicle: VehicleSpec): Promise<void> | void
  /**
   * Marca (y modelo) del catálogo ya elegidos al abrir: así llegan los enlaces de las páginas de averías por modelo
   * (/?marca=seat&modelo=ibiza). Si no existen en el catálogo, el asistente empieza desde el principio.
   */
  presetBrandId?: string | null
  presetModelId?: string | null
}

/** Asistente de 5 pasos para elegir el coche: marca → modelo → año → motorización y, al final, los kilómetros y la matrícula opcional. */
export function VehicleWizard({ onComplete, presetBrandId = null, presetModelId = null }: VehicleWizardProps) {
  const [step, setStep] = useState(0)
  const [brand, setBrand] = useState<PickedBrand | null>(null)
  const [model, setModel] = useState<PickedModel | null>(null)
  const [year, setYear] = useState<number | null>(null)
  const [engine, setEngine] = useState<EngineChoice | null>(null)
  const [saving, setSaving] = useState(false)
  const topRef = useRef<HTMLDivElement>(null)
  const firstRender = useRef(true)
  const [presetPending, setPresetPending] = useState(presetBrandId !== null)

  useEffect(() => {
    if (!presetBrandId) return
    let active = true
    const load = async () => {
      const found = (await fetchBrands()).find((b) => b.id === presetBrandId)
      if (!found) return
      const foundModel = presetModelId ? (await fetchModels(found.id)).find((m) => m.id === presetModelId) : undefined
      if (!active) return
      setBrand({ id: found.id, name: found.name, abbr: found.abbr })
      if (foundModel) setModel({ id: foundModel.id, name: foundModel.name, years: foundModel.years })
      setStep(foundModel ? 2 : 1)
    }
    // Si el catálogo no carga, el paso de la marca ya muestra su propio aviso con "Reintentar"
    load()
      .catch(() => undefined)
      .finally(() => active && setPresetPending(false))
    return () => {
      active = false
    }
  }, [presetBrandId, presetModelId])

  // Al cambiar de paso, vuelve al principio del asistente (en móvil la lista puede ser larga)
  useEffect(() => {
    if (firstRender.current) {
      firstRender.current = false
      return
    }
    const top = topRef.current?.getBoundingClientRect().top ?? 0
    if (top < 0) topRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }, [step])

  const finish = async (plate: string | null, currentKm: number) => {
    if (!brand || !model || year === null || !engine) return
    setSaving(true)
    try {
      await onComplete({ brandId: brand.id, brand: brand.name, modelId: model.id, model: model.name, year, ...engine, plate, currentKm })
    } finally {
      setSaving(false)
    }
  }

  const values: (string | null)[] = [
    brand?.name ?? null,
    model?.name ?? null,
    year ? String(year) : null,
    step === DETAILS_STEP && engine ? engineLabel(engine) : null,
  ]

  return (
    <section className="wizard plate" ref={topRef} aria-label="Elige tu coche">
      <ol className="stepper" style={{ '--progress': Math.min(step, STEPS.length - 1) / (STEPS.length - 1) } as CSSProperties}>
        {STEPS.map((label, i) => {
          const state = i < step ? 'done' : i === step ? 'current' : 'todo'
          // Con marca y modelo escritos a mano no hay paso de modelo al que volver
          const reachable = i < step && !(i === 1 && brand?.id === null)
          return (
            <li key={label} className={`stepper__item stepper__item--${state}`}>
              <button
                type="button"
                className="stepper__nut"
                disabled={!reachable || saving}
                onClick={() => setStep(i)}
                aria-current={i === step ? 'step' : undefined}
                aria-label={`Paso ${i + 1}: ${label}${values[i] ? ` (${values[i]})` : ''}`}
              >
                {i < step ? <Icon name="check" size={15} /> : i + 1}
              </button>
              <span className="stepper__label">{values[i] ?? label}</span>
            </li>
          )
        })}
      </ol>

      {presetPending && <Loading text="Buscando tu coche…" />}
      {!presetPending && step === 0 && (
        <BrandStep
          onPick={(b) => {
            setBrand(b)
            setModel(null)
            setStep(1)
          }}
          onManual={(b, modelName) => {
            setBrand(b)
            setModel({ id: null, name: modelName, years: ALL_YEARS })
            setStep(2)
          }}
        />
      )}
      {step === 1 && brand && (
        <ModelStep
          brand={brand}
          onBack={() => setStep(0)}
          onPick={(m) => {
            setModel(m)
            setStep(2)
          }}
        />
      )}
      {step === 2 && brand && model && (
        <YearStep
          model={model}
          onBack={() => setStep(brand.id ? 1 : 0)}
          onPick={(y) => {
            setYear(y)
            setStep(3)
          }}
        />
      )}
      {step === 3 && brand && model && year !== null && (
        <EngineStep
          brand={brand}
          model={model}
          year={year}
          onBack={() => setStep(2)}
          onPick={(e) => {
            setEngine(e)
            setStep(DETAILS_STEP)
          }}
        />
      )}
      {step === DETAILS_STEP && brand && model && year !== null && (
        <VehicleDetailsStep
          carName={`${brand.name} ${model.name} de ${year}`}
          saving={saving}
          onBack={() => setStep(3)}
          onSubmit={finish}
        />
      )}
    </section>
  )
}
