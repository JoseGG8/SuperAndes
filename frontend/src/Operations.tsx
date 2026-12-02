import AiOperations from './AiOperations'
import PosCrmOperations from './PosCrmOperations'
import ScmOperations from './ScmOperations'
import type { OperationsPage } from './operationsShared'
import './Operations.css'

export default function Operations({ page, roles }: { page: OperationsPage; roles: string[] }) {
  if (page === 'sales' || page === 'customers') return <PosCrmOperations page={page} roles={roles} />
  if (page === 'agents') return <AiOperations roles={roles} />
  return <ScmOperations page={page} roles={roles} />
}
