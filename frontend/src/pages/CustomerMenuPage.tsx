import { useMemo, useState } from 'react';
import { useParams } from 'react-router-dom';
import { VegBadge } from '../components/VegBadge';
import { useLiveMenu } from '../hooks/useLiveMenu';

export function CustomerMenuPage() {
  const { slug } = useParams();
  const { menu, loading, notFound, error, liveStatus, refresh } = useLiveMenu(slug);

  const [selectedCategoryId, setSelectedCategoryId] = useState<string>('ALL');
  const [search, setSearch] = useState('');
  const [vegOnly, setVegOnly] = useState(false);

  const visibleCategories = useMemo(() => {
    if (!menu) return [];
    const availableCatIds = new Set(menu.items.map((i) => i.categoryId));
    return menu.categories.filter((c) => availableCatIds.has(c.id));
  }, [menu]);

  const filteredItems = useMemo(() => {
    if (!menu) return [];
    const q = search.trim().toLowerCase();
    return menu.items.filter((item) => {
      if (vegOnly && !item.veg) return false;
      if (selectedCategoryId !== 'ALL' && item.categoryId !== selectedCategoryId) return false;
      if (q) {
        const inName = item.name.toLowerCase().includes(q);
        const inDesc = (item.description ?? '').toLowerCase().includes(q);
        if (!inName && !inDesc) return false;
      }
      return true;
    });
  }, [menu, vegOnly, selectedCategoryId, search]);

  const groupedSections = useMemo(() => {
    if (!menu) return [];
    return visibleCategories
      .filter((cat) => selectedCategoryId === 'ALL' || cat.id === selectedCategoryId)
      .map((cat) => ({
        category: cat,
        items: filteredItems.filter((item) => item.categoryId === cat.id),
      }))
      .filter((section) => section.items.length > 0);
  }, [menu, visibleCategories, selectedCategoryId, filteredItems]);

  if (loading) {
    return (
      <div className="mx-auto max-w-lg px-4 py-10">
        <div className="animate-pulse space-y-4">
          <div className="h-16 rounded-xl bg-stone-200" />
          <div className="h-10 rounded-xl bg-stone-200" />
          <div className="h-24 rounded-xl bg-stone-200" />
          <div className="h-24 rounded-xl bg-stone-200" />
        </div>
      </div>
    );
  }

  if (notFound) {
    return (
      <main className="mx-auto max-w-md px-4 py-16 text-center">
        <h1 className="text-xl font-bold text-stone-900">Menu Not Found</h1>
        <p className="mt-2 text-sm text-stone-600">
          This QR code does not match an active restaurant menu.
        </p>
      </main>
    );
  }

  if (error || !menu) {
    return (
      <main className="mx-auto max-w-md px-4 py-16 text-center">
        <h1 className="text-lg font-bold text-stone-900">Unable to Load Menu</h1>
        <p className="mt-2 text-sm text-stone-600">{error ?? 'Please check your connection.'}</p>
        <button
          type="button"
          onClick={refresh}
          className="mt-4 min-h-[44px] rounded-lg bg-stone-900 px-5 text-sm font-semibold text-white"
        >
          Retry
        </button>
      </main>
    );
  }

  const { restaurant } = menu;

  return (
    <div className="min-h-screen bg-stone-50 pb-12">
      {/* Restaurant Header */}
      <header className="border-b border-stone-200 bg-white">
        <div className="mx-auto max-w-lg px-4 py-4">
          <div className="flex items-start gap-3">
            {restaurant.logoUrl && (
              <img
                src={restaurant.logoUrl}
                alt={`${restaurant.name} logo`}
                className="h-14 w-14 shrink-0 rounded-xl border border-stone-200 object-cover"
              />
            )}
            <div className="min-w-0 flex-1">
              <div className="flex items-center justify-between gap-2">
                <h1 className="truncate text-xl font-bold text-stone-900">{restaurant.name}</h1>
                <span
                  className={`inline-flex shrink-0 items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-medium ${
                    liveStatus === 'live'
                      ? 'bg-emerald-50 text-emerald-700'
                      : 'bg-amber-50 text-amber-700'
                  }`}
                >
                  <span
                    className={`h-1.5 w-1.5 rounded-full ${
                      liveStatus === 'live' ? 'bg-emerald-600' : 'bg-amber-500'
                    }`}
                  />
                  {liveStatus === 'live' ? 'Live' : 'Syncing'}
                </span>
              </div>
              {restaurant.address && (
                <p className="mt-0.5 text-xs text-stone-600 break-words">{restaurant.address}</p>
              )}
              <div className="mt-1 flex flex-wrap gap-x-3 gap-y-0.5 text-xs text-stone-500">
                {restaurant.openingHours && <span>{restaurant.openingHours}</span>}
                {restaurant.phone && (
                  <a href={`tel:${restaurant.phone}`} className="underline hover:text-stone-800">
                    {restaurant.phone}
                  </a>
                )}
              </div>
            </div>
          </div>
        </div>
      </header>

      {/* Sticky Search, Veg Filter & Category Tabs */}
      <div className="sticky top-0 z-20 border-b border-stone-200 bg-white/95 backdrop-blur">
        <div className="mx-auto max-w-lg space-y-2.5 px-4 py-3">
          <div className="flex items-center gap-2">
            <label htmlFor="customer-search" className="sr-only">
              Search menu
            </label>
            <input
              id="customer-search"
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search dishes..."
              className="min-h-[44px] min-w-0 flex-1 rounded-xl border border-stone-300 bg-stone-50 px-3.5 text-sm focus:border-stone-900 focus:bg-white focus:outline-none"
            />
            <button
              type="button"
              aria-pressed={vegOnly}
              onClick={() => setVegOnly((v) => !v)}
              className={`inline-flex min-h-[44px] shrink-0 items-center gap-1.5 rounded-xl border px-3 text-xs font-semibold transition ${
                vegOnly
                  ? 'border-emerald-700 bg-emerald-50 text-emerald-800'
                  : 'border-stone-300 bg-white text-stone-700'
              }`}
            >
              <VegBadge veg={true} />
              <span>Veg</span>
            </button>
          </div>

          {visibleCategories.length > 0 && (
            <div
              role="tablist"
              aria-label="Menu categories"
              className="no-scrollbar flex gap-2 overflow-x-auto pb-0.5"
            >
              <button
                type="button"
                role="tab"
                aria-selected={selectedCategoryId === 'ALL'}
                onClick={() => setSelectedCategoryId('ALL')}
                className={`min-h-[38px] shrink-0 rounded-full px-3.5 text-xs font-semibold transition ${
                  selectedCategoryId === 'ALL'
                    ? 'bg-stone-900 text-white'
                    : 'bg-stone-100 text-stone-700 hover:bg-stone-200'
                }`}
              >
                All
              </button>
              {visibleCategories.map((cat) => (
                <button
                  key={cat.id}
                  type="button"
                  role="tab"
                  aria-selected={selectedCategoryId === cat.id}
                  onClick={() => setSelectedCategoryId(cat.id)}
                  className={`min-h-[38px] shrink-0 rounded-full px-3.5 text-xs font-semibold transition ${
                    selectedCategoryId === cat.id
                      ? 'bg-stone-900 text-white'
                      : 'bg-stone-100 text-stone-700 hover:bg-stone-200'
                  }`}
                >
                  {cat.name}
                </button>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Menu Items */}
      <main className="mx-auto max-w-lg px-4 pt-4">
        {groupedSections.length === 0 ? (
          <div className="rounded-xl border border-dashed border-stone-300 bg-white p-8 text-center text-sm text-stone-500">
            {menu.items.length === 0
              ? 'No items are currently available.'
              : 'No dishes match your filter.'}
          </div>
        ) : (
          <div className="space-y-6">
            {groupedSections.map(({ category, items }) => (
              <section key={category.id} aria-labelledby={`cat-${category.id}`}>
                <h2
                  id={`cat-${category.id}`}
                  className="mb-2.5 text-sm font-bold uppercase tracking-wide text-stone-700"
                >
                  {category.name}
                </h2>
                <ul className="space-y-2.5">
                  {items.map((item) => (
                    <li
                      key={item.id}
                      className="flex items-start justify-between gap-3 rounded-xl border border-stone-200 bg-white p-3.5 shadow-sm"
                    >
                      <div className="min-w-0 flex-1">
                        <div className="flex items-center gap-2">
                          <VegBadge veg={item.veg} />
                          <h3 className="text-sm font-semibold text-stone-900 break-words">
                            {item.name}
                          </h3>
                        </div>
                        <p className="mt-1 text-sm font-bold text-stone-900">
                          ₹{Number(item.priceInr).toFixed(0)}
                        </p>
                        {item.description && (
                          <p className="mt-1 text-xs leading-relaxed text-stone-600 break-words">
                            {item.description}
                          </p>
                        )}
                      </div>
                      {item.photoUrl && (
                        <img
                          src={item.photoUrl}
                          alt={item.name}
                          loading="lazy"
                          decoding="async"
                          className="h-20 w-20 shrink-0 rounded-lg border border-stone-100 object-cover"
                        />
                      )}
                    </li>
                  ))}
                </ul>
              </section>
            ))}
          </div>
        )}
      </main>
    </div>
  );
}
