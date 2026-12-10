// The controls of a view's filter bar ([UI-filters]): quick fields on the bar itself, and
// the chips with their "+ Add filter" picker. A view declares its fields; each is a list
// of values the rows may match, any of them. A quick field always shows and reads "any" when
// empty. Any other field becomes a chip once a value is picked; clicking the chip reopens its
// values, and × strikes the whole field off. A range is added from the same picker, as a chip
// that reads "any" until it is given one (range-filter.tsx).
// Option labels arrive ready to display; field labels remain translation keys.

import { ChevronDown, Plus, X } from "lucide-react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import {
  DropdownMenu,
  DropdownMenuCheckboxItem,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuSub,
  DropdownMenuSubContent,
  DropdownMenuSubTrigger,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Input } from "@/components/ui/input";
import { cn } from "@/lib/utils";

export interface FilterOption {
  value: string;
  // Already translated when it is a vocabulary label; data stays as given.
  label: string;
  // Rows that would match, counted over the other filters; null when not counted.
  count: number | null;
}

export interface FilterField {
  key: string;
  label: string;
  options: readonly FilterOption[];
  selected: readonly string[];
  onChange: (values: string[]) => void;
}

interface QuickFilterProps {
  field: FilterField;
}

export function QuickFilter({ field }: QuickFilterProps) {
  const { t } = useTranslation("common");
  const isActive = field.selected.length > 0;
  const summary = isActive ? selectedLabelsOf(field) : t("filter.any");

  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        className={cn(
          "inline-flex h-7 max-w-72 items-center gap-1 rounded-md border px-2 text-xs outline-none hover:bg-muted focus-visible:ring-[3px] focus-visible:ring-ring/50",
          isActive
            ? "bg-secondary text-secondary-foreground"
            : "bg-background text-muted-foreground",
        )}
      >
        <span className="truncate">
          {t(field.label)}: <b className={cn(isActive && "font-semibold")}>{summary}</b>
        </span>
        <ChevronDown className="size-3 shrink-0 text-muted-foreground" />
      </DropdownMenuTrigger>
      <DropdownMenuContent align="start" className="max-h-80 max-w-96 overflow-y-auto">
        <FilterOptionItems field={field} />
        {isActive && (
          <>
            <DropdownMenuSeparator />
            <DropdownMenuItem onSelect={() => field.onChange([])} className="text-xs">
              {t("filter.anyField", { field: t(field.label).toLowerCase() })}
            </DropdownMenuItem>
          </>
        )}
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

interface FilterChipProps {
  field: FilterField;
}

export function FilterChip({ field }: FilterChipProps) {
  const { t } = useTranslation("common");
  return (
    <span className="inline-flex h-7 items-center rounded-md border bg-secondary text-xs text-secondary-foreground">
      <DropdownMenu>
        <DropdownMenuTrigger className="inline-flex h-full max-w-72 items-center gap-1 rounded-l-md pr-1 pl-2 outline-none hover:bg-muted focus-visible:ring-[3px] focus-visible:ring-ring/50">
          <span className="truncate">
            {t(field.label)} <b className="font-semibold">{selectedLabelsOf(field)}</b>
          </span>
          <ChevronDown className="size-3 shrink-0 text-muted-foreground" />
        </DropdownMenuTrigger>
        <DropdownMenuContent align="start" className="max-h-80 max-w-96 overflow-y-auto">
          <FilterOptionItems field={field} />
        </DropdownMenuContent>
      </DropdownMenu>

      <button
        type="button"
        onClick={() => field.onChange([])}
        aria-label={t("filter.removeNamed", { field: t(field.label) })}
        title={t("filter.remove")}
        className="grid h-full place-items-center rounded-r-md px-1.5 text-muted-foreground outline-none hover:text-destructive focus-visible:ring-[3px] focus-visible:ring-ring/50"
      >
        <X className="size-3.5" />
      </button>
    </span>
  );
}

export interface AddableRange {
  key: string;
  label: string;
  // Already a chip on the bar, so it cannot be added again.
  isOnBar: boolean;
}

interface AddFilterMenuProps {
  // Every list field of the view, those already on the bar included.
  fields: readonly FilterField[];
  // Every range field, after the lists.
  ranges?: readonly AddableRange[];
  onAddRange?: (key: string) => void;
}

export function AddFilterMenu({ fields, ranges = [], onAddRange }: AddFilterMenuProps) {
  const { t } = useTranslation("common");
  if (fields.length === 0 && ranges.length === 0) {
    return null;
  }

  return (
    <DropdownMenu>
      <DropdownMenuTrigger className="inline-flex h-7 items-center gap-1 rounded-md border border-dashed px-2 text-xs text-muted-foreground outline-none hover:bg-muted hover:text-foreground focus-visible:ring-[3px] focus-visible:ring-ring/50">
        <Plus className="size-3.5" />
        {t("filter.add")}
      </DropdownMenuTrigger>
      {/* The range chip a pick adds opens its own editor; focus stays there. */}
      <DropdownMenuContent align="start" onCloseAutoFocus={(event) => event.preventDefault()}>
        {fields.map((field) => (
          <DropdownMenuSub key={field.key}>
            <DropdownMenuSubTrigger disabled={field.options.length === 0} className="text-xs">
              {t(field.label)}
            </DropdownMenuSubTrigger>
            <DropdownMenuSubContent className="max-h-80 overflow-y-auto">
              <FilterOptionItems field={field} />
            </DropdownMenuSubContent>
          </DropdownMenuSub>
        ))}
        {ranges.length > 0 && fields.length > 0 && <DropdownMenuSeparator />}
        {ranges.map((range) => (
          <DropdownMenuItem
            key={range.key}
            disabled={range.isOnBar}
            onSelect={() => onAddRange?.(range.key)}
            className="text-xs"
          >
            {range.label}
          </DropdownMenuItem>
        ))}
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

// ---------------------------------------------------------------- options

interface FacetCount<Value extends string> {
  value: Value;
  count: number;
}

// The values with a match, plus any picked value that no longer has one, so its chip still reads,
// and every value of `everyValue` when given: a system watchlist is built for what may match
// later (WATCH-personal-system).
export function optionsOf<Value extends string>(
  counts: readonly FacetCount<Value>[] | undefined,
  selected: readonly Value[] | undefined,
  labelOf: (value: Value) => string,
  everyValue: readonly Value[] = [],
): FilterOption[] {
  const counted = counts ?? [];
  const unmatched = [...new Set([...(selected ?? []), ...everyValue])]
    .filter((value) => !counted.some((entry) => entry.value === value))
    .map((value) => ({ value, count: 0 }));

  return [...counted, ...unmatched].map(({ value, count }) => ({
    value,
    label: labelOf(value),
    count,
  }));
}

export function byLabel(first: FilterOption, second: FilterOption): number {
  return first.label.localeCompare(second.label);
}

export function byOrderOf(order: readonly string[]) {
  return (first: FilterOption, second: FilterOption): number =>
    order.indexOf(first.value) - order.indexOf(second.value);
}

// ---------------------------------------------------------------- labels

function selectedLabelsOf(field: FilterField): string {
  const labelOf = (value: string) =>
    field.options.find((option) => option.value === value)?.label ?? value;
  return field.selected.map(labelOf).join(", ");
}

interface FilterOptionItemsProps {
  field: FilterField;
}

// Several values can be picked in one go, so a pick keeps the menu open.
function FilterOptionItems({ field }: FilterOptionItemsProps) {
  const { t } = useTranslation("common");
  const [search, setSearch] = useState("");
  const options = filteredOptionsOf(field.options, field.selected, search);
  const toggle = (value: string, isChecked: boolean) => {
    const rest = field.selected.filter((selected) => selected !== value);
    field.onChange(isChecked ? [...rest, value] : rest);
  };

  return (
    <>
      {field.options.length > 8 && (
        <Input
          autoFocus
          value={search}
          onChange={(event) => setSearch(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === "Escape" && search) {
              event.preventDefault();
              event.stopPropagation();
              setSearch("");
            } else if (
              event.key.length === 1 ||
              event.key === "Backspace" ||
              event.key === "Delete"
            ) {
              event.stopPropagation();
            }
          }}
          onKeyUp={(event) => event.stopPropagation()}
          placeholder={t("filter.search")}
          aria-label={t("filter.search")}
          className="mb-1 h-8"
        />
      )}
      {field.options.length > 8 && options.length === 0 ? (
        <p className="px-2 py-1 text-xs text-muted-foreground">{t("filter.nothingMatches")}</p>
      ) : (
        options.map((option) => (
          <DropdownMenuCheckboxItem
            key={option.value}
            checked={field.selected.includes(option.value)}
            onCheckedChange={(isChecked) => toggle(option.value, isChecked)}
            onSelect={(event) => event.preventDefault()}
            // The check mark's room only when a value is checked, so a count ends at the edge.
            className="pr-2 text-xs data-[state=checked]:pr-8"
          >
            <span className="min-w-0 flex-1 truncate">{option.label}</span>
            {option.count !== null && (
              <span className="ml-3 text-muted-foreground tabular-nums">{option.count}</span>
            )}
          </DropdownMenuCheckboxItem>
        ))
      )}
    </>
  );
}

export function filteredOptionsOf(
  options: readonly FilterOption[],
  selected: readonly string[],
  search: string,
): FilterOption[] {
  // A short list keeps its own order and needs no search.
  if (options.length <= 8) return [...options];
  const normalize = (value: string) =>
    value
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .toLocaleLowerCase();
  const needle = normalize(search.trim());
  const picked = options.filter((option) => selected.includes(option.value));
  const matching = options.filter(
    (option) => !selected.includes(option.value) && normalize(option.label).includes(needle),
  );
  return [...picked, ...matching];
}
