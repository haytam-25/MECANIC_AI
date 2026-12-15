import { useEffect, useState, type FormEvent } from 'react'

import { fetchEngines } from '../../api/endpoints.ts'
import type { EngineOption, EngineSuggestions, Fuel, VehicleSpec } from '../../api/types.ts'
import { Icon } from '../../components/Icon.tsx'
import { FUEL_LABELS, FUELS } from '../../lib/vehicle.ts'
import { Loading, StepHead } from './parts.tsx'
import { type PickedBrand, type PickedModel } from './selection.ts'

export type EngineChoice = Pick<VehicleSpec, 'engine' | 'fuel' | 'powerCv'>

interface EngineStepProps {
  brand: PickedBrand
  model: PickedModel
  year: number
  onPick(choice: EngineChoice): void
  onBack(): void
}

type Mode = 'list' | 'manual' | 'unknown'

/** El catálogo documenta códigos de motor para estas marcas. */
const BRANDS_WITH_CODES = new Set(['bmw', 'volkswagen', 'audi'])

const MANUAL_PLACEHOLDERS: Record<string, string> = {
  bmw: 'Ej.: 118d, 320d (N47), 330d (M57)…',
  volkswagen: 'Ej.: 1.9 TDI (BKC), 2.0 TDI (BKD)…',
  audi: 'Ej.: 2.0 TDI (CAGA), 1.8 TFSI…',
}

/**
 * El código va junto al nombre para que se guarde con el coche y le llegue al mecánico IA:
 * "330d (M57)", o "330d (E46) · M57" si el nombre ya lleva la generación entre paréntesis.
 */
function engineName(engine: EngineOption): string {
  if (!engine.code) return engine.name
  return engine.name.includes('(') ? `${engine.name} · ${engine.code}` : `${engine.name} (${engine.code})`
}

export function EngineStep({ brand, model, year, onPick, onBack }: EngineStepProps) {
  // Solo se pueden sugerir motorizaciones de coches del catálogo y de un año de venta conocido
  const canSuggest = Boolean(brand.id && model.id && model.years.includes(year))
  const [mode, setMode] = useState<Mode>(canSuggest ? 'list' : 'manual')
  const showCodes = Boolean(brand.id && BRANDS_WITH_CODES.has(brand.id))
  const [attempt, setAttempt] = useState(0)
  const [suggestions, setSuggestions] = useState<EngineSuggestions | null>(null)

  useEffect(() => {
    if (!canSuggest || !brand.id || !model.id) return
    let active = true
    fetchEngines(brand.id, model.id, year)
      .then((result) => active && setSuggestions(result))
      .catch(() => active && setSuggestions({ engines: [], source: 'unavailable' }))
    return () => {
      active = false
    }
  }, [canSuggest, brand.id, model.id, year, attempt])

  return (
    <div className="step">
      <StepHead title="¿Qué motor lleva?" subtitle={`${brand.name} ${model.name} de ${year}`} onBack={onBack} />

      {mode === 'list' && (
        <>
          {suggestions === null ? (
            <Loading text="Consultando las motorizaciones…" />
          ) : suggestions.engines.length === 0 ? (
            <div className="notice">
              <Icon name="alert" size={20} />
              <span>{suggestions.source === 'catalog'
                ? 'Todavía no tenemos motores registrados para este modelo y año.'
                : suggestions.source === 'limited' ? 'Se ha alcanzado el límite de consultas de motores.'
                  : 'No se ha podido obtener la lista de motores.'} Puedes escribir el motor o continuar sin saberlo.</span>
              {suggestions.source !== 'catalog' && suggestions.source !== 'limited' && (
                <button type="button" className="link-btn" onClick={() => {
                  setSuggestions(null)
                  setAttempt((previous) => previous + 1)
                }}>Reintentar</button>
              )}
            </div>
          ) : (
            <>
              <ul className="engine-list">
                {suggestions.engines.map((engine) => (
                  <li key={`${engine.name}-${engine.fuel}-${engine.powerCv}-${engine.code ?? ''}`}>
                    <button
                      type="button"
                      className="engine-card"
                      onClick={() => onPick({ engine: showCodes ? engineName(engine) : engine.name, fuel: engine.fuel, powerCv: engine.powerCv })}
                    >
                      <span className="engine-card__name">
                        {engine.name}
                        {showCodes && engine.code && (
                          <span className="engine-card__code" title="Código de motor">
                            {engine.code}
                          </span>
                        )}
                      </span>
                      <span className="engine-card__chips">
                        {engine.powerCv && <span className="chip">{engine.powerCv} CV</span>}
                        {engine.fuel && <FuelChip fuel={engine.fuel} />}
                      </span>
                    </button>
                  </li>
                ))}
              </ul>
              <p className="muted small">
                {suggestions.source === 'catalog'
                  ? showCodes
                    ? 'Selección de motores habituales. Comprueba el código en la documentación del vehículo.'
                    : 'Motores habituales de ese año. Si falta el tuyo, puedes escribirlo abajo.'
                  : suggestions.source === 'demo'
                    ? 'Lista de ejemplo: la IA está en modo demo.'
                    : 'Motorizaciones sugeridas por la IA.'}
              </p>
            </>
          )}
        </>
      )}

      {mode === 'manual' && (
        <ManualEngineForm placeholder={(brand.id && MANUAL_PLACEHOLDERS[brand.id]) || undefined} onSubmit={onPick} />
      )}

      {mode === 'unknown' && (
        <div className="fuel-picker">
          <p>¿Sabes al menos qué combustible usa?</p>
          <div className="chip-row">
            {FUELS.filter((f) => f !== 'GNC').map((fuel) => (
              <button key={fuel} type="button" className="chip chip--button" onClick={() => onPick({ engine: null, fuel, powerCv: null })}>
                {FUEL_LABELS[fuel]}
              </button>
            ))}
          </div>
          <button type="button" className="btn btn--ghost btn--block" onClick={() => onPick({ engine: null, fuel: null, powerCv: null })}>
            Tampoco lo sé, continuar
          </button>
        </div>
      )}

      <div className="step-alt">
        {mode !== 'unknown' && (
          <button type="button" className="btn btn--ghost btn--block" onClick={() => setMode('unknown')}>
            No sé qué motor tiene
          </button>
        )}
        {mode !== 'manual' && (
          <button type="button" className="link-btn" onClick={() => setMode('manual')}>
            <Icon name="edit" size={16} /> Escribir la motorización
          </button>
        )}
        {mode !== 'list' && canSuggest && (
          <button type="button" className="link-btn" onClick={() => setMode('list')}>
            Ver la lista de motores
          </button>
        )}
      </div>
    </div>
  )
}

function FuelChip({ fuel }: { fuel: Fuel }) {
  return <span className={`chip chip--fuel chip--${fuel.toLowerCase()}`}>{FUEL_LABELS[fuel]}</span>
}

function ManualEngineForm({
  placeholder = 'Ej.: 1.6 TDI, 1.2 PureTech, 1.5 dCi…',
  onSubmit,
}: {
  placeholder?: string
  onSubmit(choice: EngineChoice): void
}) {
  const [engine, setEngine] = useState('')
  const [fuel, setFuel] = useState<Fuel | null>(null)
  const [power, setPower] = useState('')
  const powerCv = Number.parseInt(power, 10)
  const validPower = power === '' || (powerCv >= 1 && powerCv <= 2000)
  const valid = (engine.trim().length > 0 || fuel !== null) && validPower

  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (!valid) return
    onSubmit({ engine: engine.trim() || null, fuel, powerCv: power === '' ? null : powerCv })
  }

  return (
    <form className="manual-form" onSubmit={submit}>
      <label className="field">
        <span className="field__label">Motor</span>
        <input
          value={engine}
          onChange={(e) => setEngine(e.target.value)}
          placeholder={placeholder}
          maxLength={100}
        />
      </label>
      <fieldset className="field">
        <legend className="field__label">Combustible</legend>
        <div className="chip-row">
          {FUELS.map((f) => (
            <button
              key={f}
              type="button"
              className={`chip chip--button ${fuel === f ? 'chip--selected' : ''}`}
              aria-pressed={fuel === f}
              onClick={() => setFuel(fuel === f ? null : f)}
            >
              {FUEL_LABELS[f]}
            </button>
          ))}
        </div>
      </fieldset>
      <label className="field field--short">
        <span className="field__label">Potencia (CV, opcional)</span>
        <input
          value={power}
          onChange={(e) => setPower(e.target.value.replace(/\D/g, ''))}
          inputMode="numeric"
          maxLength={4}
          aria-invalid={!validPower}
        />
      </label>
      <button type="submit" className="btn btn--primary btn--block" disabled={!valid}>
        Continuar
      </button>
    </form>
  )
}
