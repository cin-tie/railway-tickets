import { useQuery } from '@tanstack/react-query'
import { api } from './api'
import type { CarriageType, RouteFull, StationFull, Train } from './types'

/** Справочники меняются редко, поэтому кэш живёт 30 секунд. После правок вкладки сбрасывают его сами. */
export const useStations = () =>
  useQuery({ queryKey: ['stations'], queryFn: () => api<StationFull[]>('GET', '/api/catalog/stations'), staleTime: 30_000 })

export const useCarriageTypes = () =>
  useQuery({
    queryKey: ['carriage-types'],
    queryFn: () => api<CarriageType[]>('GET', '/api/catalog/carriage-types'),
    staleTime: 30_000,
  })

export const useTrains = () =>
  useQuery({ queryKey: ['trains'], queryFn: () => api<Train[]>('GET', '/api/catalog/trains'), staleTime: 30_000 })

export const useRoutes = () =>
  useQuery({ queryKey: ['routes'], queryFn: () => api<RouteFull[]>('GET', '/api/catalog/routes'), staleTime: 30_000 })
