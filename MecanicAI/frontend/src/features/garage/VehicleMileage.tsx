import { useState, type FormEvent } from 'react'

import type { Vehicle } from '../../api/types.ts'
import { Icon } from '../../components/Icon.tsx'
import { useSession } from '../../context/session.ts'
import { useToast } from '../../context/toast.ts'
import { formatKm, parseKm } from '../report/health.ts'
import { KilometersField } from './KilometersField.tsx'

export function VehicleMileage({ vehicle }: { vehicle: Vehicle }) {
  const { updateKilometers } = useSession()
  const toast = useToast()
  const [draft, setDraft] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)
  const km = parseKm(draft ?? '')

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (km === null || saving) return
    setSaving(true)
    try {
      await updateKilometers(vehicle.id, km)
      setDraft(null)
      toast('Kilometraje actualizado', 'success')
    } catch {
      toast('No se pudo guardar el kilometraje.', 'error')
    } finally {
      setSaving(false)
    }
  }

  return draft === null ? (
    <div className="plate car-plate mileage">
      <Icon name="gauge" size={20} />
      <span className="car-plate__text">
        <span>Kilómetros actuales</span>
        <strong>{vehicle.currentKm == null ? 'Pendientes' : formatKm(vehicle.currentKm)}</strong>
      </span>
      <button className="btn btn--ghost btn--xs" type="button" onClick={() => setDraft(String(vehicle.currentKm ?? ''))}>
        {vehicle.currentKm == null ? 'Añadir km' : 'Actualizar km'}
      </button>
    </div>
  ) : (
    <form className="plate manual-form mileage" onSubmit={submit}>
      <KilometersField value={draft} onChange={setDraft} />
      {km !== null && vehicle.currentKm != null && km < vehicle.currentKm && (
        <p className="muted small">Vas a reducir el kilometraje guardado. El historial de reparaciones se conservará.</p>
      )}
      <button className="btn btn--primary" disabled={saving || km === null}>Guardar kilómetros</button>
      <button type="button" className="link-btn" disabled={saving} onClick={() => setDraft(null)}>Cancelar</button>
    </form>
  )
}
