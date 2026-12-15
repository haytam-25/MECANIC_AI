import { parseKm } from '../report/health.ts'

export function KilometersField({ value, onChange }: { value: string; onChange(value: string): void }) {
  const invalid = value !== '' && parseKm(value) === null
  return (
    <label className="field">
      <span className="field__label">Kilómetros actuales (obligatorio)</span>
      <input
        required
        inputMode="numeric"
        enterKeyHint="done"
        autoComplete="off"
        placeholder="Ej. 150.000"
        maxLength={12}
        value={value}
        onChange={(event) => onChange(event.target.value)}
        aria-invalid={invalid}
        aria-describedby={invalid ? 'km-error' : undefined}
      />
      {invalid && <span className="field-error" id="km-error">Escribe un número entero entre 0 y 2.000.000 km.</span>}
    </label>
  )
}
