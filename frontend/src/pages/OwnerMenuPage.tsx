import { FormEvent, useEffect, useMemo, useState } from 'react';
import { api, ApiError } from '../api/client';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { VegBadge } from '../components/VegBadge';
import type { Category, OwnerItem } from '../types';

export function OwnerMenuPage() {
  const [categories, setCategories] = useState<Category[]>([]);
  const [items, setItems] = useState<OwnerItem[]>([]);
  const [selectedCatId, setSelectedCatId] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Category forms
  const [newCatName, setNewCatName] = useState('');
  const [renamingCatId, setRenamingCatId] = useState<string | null>(null);
  const [renameValue, setRenameValue] = useState('');

  // Item form
  const [editingItem, setEditingItem] = useState<OwnerItem | null>(null);
  const [showItemForm, setShowItemForm] = useState(false);
  const [itemName, setItemName] = useState('');
  const [itemPrice, setItemPrice] = useState('');
  const [itemDesc, setItemDesc] = useState('');
  const [itemVeg, setItemVeg] = useState(true);
  const [itemCatId, setItemCatId] = useState('');
  const [itemPhotoFile, setItemPhotoFile] = useState<File | null>(null);
  const [savingItem, setSavingItem] = useState(false);

  // Confirm delete dialog
  const [confirmTarget, setConfirmTarget] = useState<
    { type: 'category'; id: string; name: string } | { type: 'item'; id: string; name: string } | null
  >(null);
  const [deleting, setDeleting] = useState(false);

  const load = async () => {
    try {
      const data = await api.getOwnerItems();
      setCategories(data.categories);
      setItems(data.items);
      setSelectedCatId((prev) =>
        prev && data.categories.some((c) => c.id === prev) ? prev : data.categories[0]?.id ?? null
      );
      setError(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to load menu');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const visibleItems = useMemo(
    () => items.filter((i) => i.categoryId === selectedCatId),
    [items, selectedCatId]
  );

  const handleAddCategory = async (e: FormEvent) => {
    e.preventDefault();
    if (!newCatName.trim()) return;
    setError(null);
    try {
      const created = await api.createCategory(newCatName.trim());
      setCategories((prev) => [...prev, created]);
      setSelectedCatId(created.id);
      setNewCatName('');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to add category');
    }
  };

  const handleRenameCategory = async (id: string) => {
    if (!renameValue.trim()) return;
    setError(null);
    try {
      const updated = await api.renameCategory(id, renameValue.trim());
      setCategories((prev) => prev.map((c) => (c.id === id ? updated : c)));
      setRenamingCatId(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to rename category');
    }
  };

  const moveCategory = async (index: number, dir: -1 | 1) => {
    const target = index + dir;
    if (target < 0 || target >= categories.length) return;
    const next = [...categories];
    [next[index], next[target]] = [next[target], next[index]];
    setCategories(next);
    try {
      const saved = await api.reorderCategories(next.map((c) => c.id));
      setCategories(saved);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to reorder categories');
      load();
    }
  };

  const openNewItemForm = () => {
    if (!selectedCatId) return;
    setEditingItem(null);
    setItemName('');
    setItemPrice('');
    setItemDesc('');
    setItemVeg(true);
    setItemCatId(selectedCatId);
    setItemPhotoFile(null);
    setShowItemForm(true);
  };

  const openEditItemForm = (item: OwnerItem) => {
    setEditingItem(item);
    setItemName(item.name);
    setItemPrice(String(item.priceInr));
    setItemDesc(item.description ?? '');
    setItemVeg(item.veg);
    setItemCatId(item.categoryId);
    setItemPhotoFile(null);
    setShowItemForm(true);
  };

  const handleSaveItem = async (e: FormEvent) => {
    e.preventDefault();
    setSavingItem(true);
    setError(null);
    try {
      const payload = {
        categoryId: itemCatId,
        name: itemName.trim(),
        description: itemDesc.trim() || null,
        priceInr: Number(itemPrice),
        veg: itemVeg,
      };
      let saved = editingItem
        ? await api.updateItem(editingItem.id, payload)
        : await api.createItem(payload);

      if (itemPhotoFile) {
        saved = await api.uploadItemPhoto(saved.id, itemPhotoFile);
      }

      setItems((prev) =>
        editingItem ? prev.map((i) => (i.id === saved.id ? saved : i)) : [...prev, saved]
      );
      setSelectedCatId(saved.categoryId);
      setShowItemForm(false);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to save item');
    } finally {
      setSavingItem(false);
    }
  };

  const moveItem = async (index: number, dir: -1 | 1) => {
    if (!selectedCatId) return;
    const target = index + dir;
    if (target < 0 || target >= visibleItems.length) return;
    const nextCatItems = [...visibleItems];
    [nextCatItems[index], nextCatItems[target]] = [nextCatItems[target], nextCatItems[index]];

    const otherItems = items.filter((i) => i.categoryId !== selectedCatId);
    setItems([...otherItems, ...nextCatItems]);
    try {
      await api.reorderItems(
        selectedCatId,
        nextCatItems.map((i) => i.id)
      );
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to reorder items');
      load();
    }
  };

  const handleConfirmDelete = async () => {
    if (!confirmTarget) return;
    setDeleting(true);
    setError(null);
    try {
      if (confirmTarget.type === 'category') {
        await api.deleteCategory(confirmTarget.id);
        const remainingCats = categories.filter((c) => c.id !== confirmTarget.id);
        setCategories(remainingCats);
        setItems((prev) => prev.filter((i) => i.categoryId !== confirmTarget.id));
        if (selectedCatId === confirmTarget.id) {
          setSelectedCatId(remainingCats[0]?.id ?? null);
        }
      } else {
        await api.deleteItem(confirmTarget.id);
        setItems((prev) => prev.filter((i) => i.id !== confirmTarget.id));
      }
      setConfirmTarget(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to delete');
    } finally {
      setDeleting(false);
    }
  };

  if (loading) {
    return <p className="py-12 text-center text-sm text-stone-500">Loading menu editor...</p>;
  }

  return (
    <div className="space-y-6">
      <h1 className="text-xl font-bold text-stone-900">Menu Editor</h1>

      {error && (
        <div role="alert" className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
          {error}
        </div>
      )}

      {/* Categories Section */}
      <section className="rounded-xl border border-stone-200 bg-white p-4">
        <h2 className="text-base font-semibold text-stone-900">Categories</h2>

        <form onSubmit={handleAddCategory} className="mt-3 flex gap-2">
          <input
            type="text"
            value={newCatName}
            onChange={(e) => setNewCatName(e.target.value)}
            placeholder="New category name (e.g. Starters)"
            maxLength={100}
            required
            className="flex-1 rounded-lg border border-stone-300 px-3 py-2 text-sm focus:border-stone-900 focus:outline-none"
          />
          <button
            type="submit"
            className="min-h-[44px] rounded-lg bg-stone-900 px-4 text-sm font-semibold text-white hover:bg-stone-800"
          >
            Add
          </button>
        </form>

        {categories.length === 0 ? (
          <p className="mt-4 text-sm text-stone-500">Add your first category to start building your menu.</p>
        ) : (
          <ul className="mt-4 space-y-2">
            {categories.map((cat, idx) => {
              const selected = cat.id === selectedCatId;
              const count = items.filter((i) => i.categoryId === cat.id).length;
              return (
                <li
                  key={cat.id}
                  className={`flex flex-wrap items-center justify-between gap-2 rounded-lg border px-3 py-2 ${
                    selected ? 'border-stone-900 bg-stone-50' : 'border-stone-200'
                  }`}
                >
                  {renamingCatId === cat.id ? (
                    <div className="flex flex-1 items-center gap-2">
                      <input
                        type="text"
                        value={renameValue}
                        onChange={(e) => setRenameValue(e.target.value)}
                        maxLength={100}
                        className="flex-1 rounded border border-stone-300 px-2.5 py-1.5 text-sm"
                      />
                      <button
                        type="button"
                        onClick={() => handleRenameCategory(cat.id)}
                        className="min-h-[36px] rounded bg-stone-900 px-3 text-xs font-semibold text-white"
                      >
                        Save
                      </button>
                      <button
                        type="button"
                        onClick={() => setRenamingCatId(null)}
                        className="min-h-[36px] rounded border border-stone-300 px-3 text-xs"
                      >
                        Cancel
                      </button>
                    </div>
                  ) : (
                    <>
                      <button
                        type="button"
                        onClick={() => setSelectedCatId(cat.id)}
                        className="flex min-h-[36px] flex-1 items-center gap-2 text-left text-sm font-medium text-stone-900"
                      >
                        <span>{cat.name}</span>
                        <span className="rounded-full bg-stone-200 px-2 py-0.5 text-xs text-stone-700">{count}</span>
                      </button>
                      <div className="flex items-center gap-1">
                        <button
                          type="button"
                          aria-label={`Move ${cat.name} up`}
                          disabled={idx === 0}
                          onClick={() => moveCategory(idx, -1)}
                          className="min-h-[36px] rounded border border-stone-200 px-2 text-xs disabled:opacity-30"
                        >
                          ↑
                        </button>
                        <button
                          type="button"
                          aria-label={`Move ${cat.name} down`}
                          disabled={idx === categories.length - 1}
                          onClick={() => moveCategory(idx, 1)}
                          className="min-h-[36px] rounded border border-stone-200 px-2 text-xs disabled:opacity-30"
                        >
                          ↓
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setRenamingCatId(cat.id);
                            setRenameValue(cat.name);
                          }}
                          className="min-h-[36px] rounded border border-stone-200 px-2.5 text-xs text-stone-700 hover:bg-stone-100"
                        >
                          Rename
                        </button>
                        <button
                          type="button"
                          onClick={() => setConfirmTarget({ type: 'category', id: cat.id, name: cat.name })}
                          className="min-h-[36px] rounded border border-red-200 px-2.5 text-xs text-red-700 hover:bg-red-50"
                        >
                          Delete
                        </button>
                      </div>
                    </>
                  )}
                </li>
              );
            })}
          </ul>
        )}
      </section>

      {/* Items Section */}
      {selectedCatId && (
        <section className="rounded-xl border border-stone-200 bg-white p-4">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-base font-semibold text-stone-900">
              Items in {categories.find((c) => c.id === selectedCatId)?.name}
            </h2>
            <button
              type="button"
              onClick={openNewItemForm}
              className="min-h-[44px] rounded-lg bg-stone-900 px-4 text-sm font-semibold text-white hover:bg-stone-800"
            >
              + Add Item
            </button>
          </div>

          {showItemForm && (
            <form onSubmit={handleSaveItem} className="mt-4 space-y-3 rounded-xl border border-stone-200 bg-stone-50 p-4">
              <h3 className="text-sm font-semibold text-stone-900">
                {editingItem ? 'Edit Item' : 'New Item'}
              </h3>
              <div className="grid gap-3 sm:grid-cols-2">
                <div>
                  <label className="block text-xs font-medium text-stone-700">Item Name</label>
                  <input
                    type="text"
                    required
                    maxLength={150}
                    value={itemName}
                    onChange={(e) => setItemName(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-stone-300 bg-white px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-stone-700">Price (INR)</label>
                  <input
                    type="number"
                    required
                    min="0"
                    step="0.01"
                    value={itemPrice}
                    onChange={(e) => setItemPrice(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-stone-300 bg-white px-3 py-2 text-sm"
                  />
                </div>
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <div>
                  <label className="block text-xs font-medium text-stone-700">Category</label>
                  <select
                    value={itemCatId}
                    onChange={(e) => setItemCatId(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-stone-300 bg-white px-3 py-2 text-sm"
                  >
                    {categories.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-stone-700">Dietary Type</label>
                  <div className="mt-1 flex gap-2">
                    <button
                      type="button"
                      onClick={() => setItemVeg(true)}
                      className={`min-h-[38px] flex-1 rounded-lg border px-3 text-xs font-semibold ${
                        itemVeg ? 'border-emerald-700 bg-emerald-50 text-emerald-800' : 'border-stone-300 bg-white'
                      }`}
                    >
                      Veg
                    </button>
                    <button
                      type="button"
                      onClick={() => setItemVeg(false)}
                      className={`min-h-[38px] flex-1 rounded-lg border px-3 text-xs font-semibold ${
                        !itemVeg ? 'border-red-700 bg-red-50 text-red-800' : 'border-stone-300 bg-white'
                      }`}
                    >
                      Non-Veg
                    </button>
                  </div>
                </div>
              </div>

              <div>
                <label className="block text-xs font-medium text-stone-700">Description (optional)</label>
                <textarea
                  rows={2}
                  maxLength={2000}
                  value={itemDesc}
                  onChange={(e) => setItemDesc(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-stone-300 bg-white px-3 py-2 text-sm"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-stone-700">
                  Photo (optional, PNG/JPEG/WebP, max 2 MB)
                </label>
                <input
                  type="file"
                  accept="image/png,image/jpeg,image/webp"
                  onChange={(e) => setItemPhotoFile(e.target.files?.[0] ?? null)}
                  className="mt-1 block w-full text-xs text-stone-600"
                />
              </div>

              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setShowItemForm(false)}
                  className="min-h-[40px] rounded-lg border border-stone-300 bg-white px-4 text-sm"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingItem}
                  className="min-h-[40px] rounded-lg bg-stone-900 px-4 text-sm font-semibold text-white disabled:opacity-50"
                >
                  {savingItem ? 'Saving...' : 'Save Item'}
                </button>
              </div>
            </form>
          )}

          {visibleItems.length === 0 ? (
            <p className="mt-4 text-sm text-stone-500">No items in this category yet.</p>
          ) : (
            <ul className="mt-4 space-y-2">
              {visibleItems.map((item, idx) => (
                <li
                  key={item.id}
                  className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-stone-200 p-3"
                >
                  <div className="flex min-w-0 flex-1 items-start gap-3">
                    {item.photoUrl && (
                      <img
                        src={item.photoUrl}
                        alt={item.name}
                        className="h-12 w-12 shrink-0 rounded-lg object-cover"
                      />
                    )}
                    <div className="min-w-0">
                      <div className="flex items-center gap-2">
                        <VegBadge veg={item.veg} />
                        <span className="truncate font-medium text-stone-900">{item.name}</span>
                        <span className="text-sm font-semibold text-stone-800">₹{Number(item.priceInr).toFixed(2)}</span>
                      </div>
                      {item.description && (
                        <p className="mt-0.5 line-clamp-2 text-xs text-stone-500">{item.description}</p>
                      )}
                    </div>
                  </div>
                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      aria-label={`Move ${item.name} up`}
                      disabled={idx === 0}
                      onClick={() => moveItem(idx, -1)}
                      className="min-h-[36px] rounded border border-stone-200 px-2 text-xs disabled:opacity-30"
                    >
                      ↑
                    </button>
                    <button
                      type="button"
                      aria-label={`Move ${item.name} down`}
                      disabled={idx === visibleItems.length - 1}
                      onClick={() => moveItem(idx, 1)}
                      className="min-h-[36px] rounded border border-stone-200 px-2 text-xs disabled:opacity-30"
                    >
                      ↓
                    </button>
                    <button
                      type="button"
                      onClick={() => openEditItemForm(item)}
                      className="min-h-[36px] rounded border border-stone-200 px-2.5 text-xs text-stone-700 hover:bg-stone-100"
                    >
                      Edit
                    </button>
                    <button
                      type="button"
                      onClick={() => setConfirmTarget({ type: 'item', id: item.id, name: item.name })}
                      className="min-h-[36px] rounded border border-red-200 px-2.5 text-xs text-red-700 hover:bg-red-50"
                    >
                      Delete
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </section>
      )}

      <ConfirmDialog
        open={confirmTarget !== null}
        title={confirmTarget?.type === 'category' ? 'Delete Category?' : 'Delete Item?'}
        message={
          confirmTarget?.type === 'category'
            ? `Deleting "${confirmTarget.name}" will permanently delete all items inside it.`
            : `Permanently delete "${confirmTarget?.name}"? It cannot be undone.`
        }
        busy={deleting}
        onCancel={() => setConfirmTarget(null)}
        onConfirm={handleConfirmDelete}
      />
    </div>
  );
}
