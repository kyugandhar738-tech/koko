import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, ApiError } from '../api/client';
import { VegBadge } from '../components/VegBadge';
import type { OwnerItem, OwnerItemsOverview } from '../types';

export function OwnerTodayPage() {
  const [overview, setOverview] = useState<OwnerItemsOverview | null>(null);
  const [search, setSearch] = useState('');
  const [busyId, setBusyId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    try {
      const data = await api.getOwnerItems();
      setOverview(data);
      setError(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to load items');
    }
  };

  useEffect(() => {
    load();
  }, []);

  const categoryNames = useMemo(() => {
    const map = new Map<string, string>();
    overview?.categories.forEach((c) => map.set(c.id, c.name));
    return map;
  }, [overview]);

  const filteredItems = useMemo(() => {
    if (!overview) return [];
    const q = search.trim().toLowerCase();
    if (!q) return overview.items;
    return overview.items.filter(
      (item) =>
        item.name.toLowerCase().includes(q) ||
        (categoryNames.get(item.categoryId) ?? '').toLowerCase().includes(q)
    );
  }, [overview, search, categoryNames]);

  const droppedItems = useMemo(
    () => (overview ? overview.items.filter((i) => i.droppedToday) : []),
    [overview]
  );

  const toggleAvailability = async (item: OwnerItem) => {
    setBusyId(item.id);
    setError(null);
    try {
      const updated = item.droppedToday ? await api.restoreItem(item.id) : await api.dropItem(item.id);
      setOverview((prev) =>
        prev
          ? { ...prev, items: prev.items.map((i) => (i.id === updated.id ? updated : i)) }
          : prev
      );
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to update availability');
    } finally {
      setBusyId(null);
    }
  };

  if (!overview) {
    return (
      <div className="py-12 text-center text-sm text-stone-500">
        {error ? <p className="text-red-600">{error}</p> : 'Loading today’s menu...'}
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 className="text-xl font-bold text-stone-900">Today’s Availability</h1>
          <p className="text-sm text-stone-600">
            Business Day: <span className="font-medium text-stone-900">{overview.businessDate}</span> · Resets at{' '}
            <span className="font-medium text-stone-900">{overview.dayResetTime.slice(0, 5)}</span> ({overview.timezone})
          </p>
        </div>
      </div>

      {error && (
        <div role="alert" className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
          {error}
        </div>
      )}

      <div>
        <label htmlFor="today-search" className="sr-only">
          Search items
        </label>
        <input
          id="today-search"
          type="search"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search dishes or categories..."
          className="w-full rounded-xl border border-stone-300 bg-white px-4 py-2.5 text-sm focus:border-stone-900 focus:outline-none"
        />
      </div>

      {/* Dropped Today list */}
      <section aria-labelledby="dropped-heading" className="rounded-xl border border-amber-200 bg-amber-50/70 p-4">
        <h2 id="dropped-heading" className="text-sm font-semibold uppercase tracking-wide text-amber-900">
          Dropped Today ({droppedItems.length})
        </h2>
        {droppedItems.length === 0 ? (
          <p className="mt-1 text-sm text-amber-800">All menu items are currently live for customers.</p>
        ) : (
          <ul className="mt-3 space-y-2">
            {droppedItems.map((item) => (
              <li
                key={item.id}
                className="flex items-center justify-between gap-3 rounded-lg border border-amber-200 bg-white px-3 py-2"
              >
                <div className="flex min-w-0 items-center gap-2">
                  <VegBadge veg={item.veg} />
                  <span className="truncate text-sm font-medium text-stone-900">{item.name}</span>
                  <span className="text-xs text-stone-500">₹{Number(item.priceInr).toFixed(0)}</span>
                </div>
                <button
                  type="button"
                  disabled={busyId === item.id}
                  onClick={() => toggleAvailability(item)}
                  className="min-h-[44px] shrink-0 rounded-lg bg-emerald-700 px-3.5 text-xs font-semibold text-white hover:bg-emerald-800 disabled:opacity-50"
                >
                  {busyId === item.id ? 'Restoring...' : 'Undo'}
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>

      {/* All Items */}
      <section aria-labelledby="all-items-heading">
        <h2 id="all-items-heading" className="mb-3 text-sm font-semibold uppercase tracking-wide text-stone-600">
          All Items ({filteredItems.length})
        </h2>
        {overview.items.length === 0 ? (
          <div className="rounded-xl border border-dashed border-stone-300 bg-white p-8 text-center">
            <p className="text-sm text-stone-600">No menu items yet.</p>
            <Link
              to="/owner/menu"
              className="mt-3 inline-flex min-h-[44px] items-center rounded-lg bg-stone-900 px-4 text-sm font-semibold text-white"
            >
              Add Categories & Items
            </Link>
          </div>
        ) : filteredItems.length === 0 ? (
          <p className="text-sm text-stone-500">No items match “{search}”.</p>
        ) : (
          <ul className="space-y-2">
            {filteredItems.map((item) => (
              <li
                key={item.id}
                className={`flex items-center justify-between gap-3 rounded-xl border bg-white px-4 py-3 ${
                  item.droppedToday ? 'border-stone-200 opacity-75' : 'border-stone-200'
                }`}
              >
                <div className="min-w-0 flex-1">
                  <div className="flex items-center gap-2">
                    <VegBadge veg={item.veg} />
                    <span className={`truncate font-medium ${item.droppedToday ? 'line-through text-stone-500' : 'text-stone-900'}`}>
                      {item.name}
                    </span>
                  </div>
                  <p className="mt-0.5 text-xs text-stone-500">
                    {categoryNames.get(item.categoryId) ?? 'Uncategorized'} · ₹{Number(item.priceInr).toFixed(2)}
                  </p>
                </div>
                <button
                  type="button"
                  aria-pressed={item.droppedToday}
                  disabled={busyId === item.id}
                  onClick={() => toggleAvailability(item)}
                  className={`min-h-[44px] shrink-0 rounded-lg px-3.5 text-xs font-semibold transition disabled:opacity-50 ${
                    item.droppedToday
                      ? 'bg-emerald-700 text-white hover:bg-emerald-800'
                      : 'border border-stone-300 bg-stone-50 text-stone-800 hover:bg-stone-100'
                  }`}
                >
                  {busyId === item.id
                    ? 'Updating...'
                    : item.droppedToday
                    ? 'Undo'
                    : 'Drop for today'}
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
