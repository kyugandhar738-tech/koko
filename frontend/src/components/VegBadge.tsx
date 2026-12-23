export function VegBadge({ veg }: { veg: boolean }) {
  return (
    <span
      className={`inline-flex h-4 w-4 shrink-0 items-center justify-center rounded-sm border-2 ${
        veg ? 'border-emerald-700' : 'border-red-700'
      }`}
      aria-label={veg ? 'Vegetarian' : 'Non-Vegetarian'}
      title={veg ? 'Vegetarian' : 'Non-Vegetarian'}
    >
      <span
        className={`h-2 w-2 rounded-full ${veg ? 'bg-emerald-700' : 'bg-red-700'}`}
      />
    </span>
  );
}
