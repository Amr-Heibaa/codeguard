// Typed mock API bodies for UI work before the backend endpoints exist.
// They are the frozen contract-v1 fixtures, so mocks can never drift from the contract
// (contract.test.ts checks each fixture's shape). Label any screen fed by these as mock data.
import complete from '../../../docs/architecture/fixtures/complete.example.json'
import error from '../../../docs/architecture/fixtures/error.example.json'
import failed from '../../../docs/architecture/fixtures/failed.example.json'
import partial from '../../../docs/architecture/fixtures/partial.example.json'
import rules from '../../../docs/architecture/fixtures/rules.example.json'
import type { AnalysisResult, ErrorResponse, RuleCatalogResponse } from '@/types/contract'

export const mockResults = {
  complete: complete as AnalysisResult,
  partial: partial as AnalysisResult,
  failed: failed as AnalysisResult,
}
export const mockRuleCatalog = rules as RuleCatalogResponse
export const mockError = error as ErrorResponse
