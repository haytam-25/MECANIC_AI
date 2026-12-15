import { useCallback } from 'react'

import { createRepair, deleteRepair, fetchRepairs, updateRepair } from '../../api/endpoints.ts'
import { ApiError } from '../../api/http.ts'
import type { Repair, RepairInput } from '../../api/types.ts'
import { useSession } from '../../context/session.ts'
import { newGuestRepair } from '../../lib/guestGarage.ts'
import { useAccountList } from '../../lib/useAccountList.ts'
import { sortRepairs } from './diary.ts'

/** Mismo error que da el servidor cuando el diario está lleno. */
function diaryFull(max: number): ApiError {
  return new ApiError(
    409,
    'REPAIR_LIMIT',
    `Tu diario está lleno (máximo ${max} reparaciones entre todos tus coches). Borra alguna para apuntar otra.`,
  )
}

/**
 * Historial de reparaciones de todos los coches (null mientras se carga). Con cuenta se guarda en el servidor; como
 * invitado, en el garaje de esta pestaña.
 */
export function useRepairs() {
  const { me, recordReading, guestRepairs, saveGuestRepair, removeGuestRepair } = useSession()
  const authenticated = Boolean(me?.authenticated)
  const max = me?.features.maxRepairs ?? 0
  const [account, setAccount] = useAccountList(authenticated, fetchRepairs)

  const repairs = authenticated ? account : guestRepairs

  /** Apunta una reparación nueva o, con `id`, corrige esa. */
  const save = useCallback(
    async (input: RepairInput, id?: string): Promise<Repair> => {
      if (authenticated) {
        const saved = id ? await updateRepair(id, input) : await createRepair(input)
        setAccount((list) => sortRepairs([saved, ...(list ?? []).filter((r) => r.id !== saved.id)]))
        recordReading(saved.vehicleId, saved.km)
        return saved
      }
      const existing = id ? guestRepairs.find((r) => r.id === id) : undefined
      if (!existing && max > 0 && guestRepairs.length >= max) throw diaryFull(max)
      const saved = existing ? { ...existing, ...input } : newGuestRepair(input)
      saveGuestRepair(saved)
      recordReading(saved.vehicleId, saved.km)
      return saved
    },
    [authenticated, guestRepairs, max, recordReading, saveGuestRepair, setAccount],
  )

  const remove = useCallback(
    async (id: string) => {
      if (authenticated) {
        await deleteRepair(id)
        setAccount((list) => (list ?? []).filter((r) => r.id !== id))
        return
      }
      removeGuestRepair(id)
    },
    [authenticated, removeGuestRepair, setAccount],
  )

  return { repairs, save, remove, max }
}
