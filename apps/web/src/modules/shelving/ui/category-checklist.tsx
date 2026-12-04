import { Folder01Icon, Tick02Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import type { CategoryDetailResponse } from '@/lib/api/schema'
import { cn } from '@/lib/styling/class-names'
import { MenuSectionLabel } from './menu-section-label'
import { NewCategoryField } from './new-category-field'

interface CategoryChecklistProps {
  categories: CategoryDetailResponse[]
  shelvedIn: Set<number>
  onToggle: (categoryId: number, shelved: boolean) => void
  onCreate: (name: string, onCreated: () => void) => void
}

interface CategoryToggleProps {
  category: CategoryDetailResponse
  checked: boolean
  onToggle: (categoryId: number, shelved: boolean) => void
}

function CategoryToggle({ category, checked, onToggle }: Readonly<CategoryToggleProps>) {
  return (
    <button
      type='button'
      onClick={() => {
        onToggle(category.id, !checked)
      }}
      aria-pressed={checked}
      className='flex w-full items-center gap-2.5 rounded-lg px-2 py-1.5 text-sm transition-colors hover:bg-secondary'
    >
      <Icon icon={Folder01Icon} size={15} className={checked ? 'text-primary' : 'text-muted-foreground'} />
      <span className={cn('min-w-0 flex-1 truncate text-left', checked ? 'text-foreground' : 'text-muted-foreground')}>
        {category.name}
      </span>
      {checked && <Icon icon={Tick02Icon} size={15} strokeWidth={2.5} className='shrink-0 text-primary' />}
    </button>
  )
}

/** The shelves of the menu: a checked shelf holds the novel, and a new one can be created on the spot. */
export function CategoryChecklist({ categories, shelvedIn, onToggle, onCreate }: Readonly<CategoryChecklistProps>) {
  return (
    <div className='border-t border-border px-2.5 py-2.5'>
      <MenuSectionLabel>Étagères</MenuSectionLabel>
      {categories.length > 0 && (
        <div className='mt-1 max-h-44 overflow-y-auto'>
          {categories.map((category) => (
            <CategoryToggle key={category.id} category={category} checked={shelvedIn.has(category.id)} onToggle={onToggle} />
          ))}
        </div>
      )}
      <NewCategoryField onCreate={onCreate} />
    </div>
  )
}
