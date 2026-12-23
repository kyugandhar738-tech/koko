import { FormEvent, useEffect, useState } from 'react';
import { api, ApiError } from '../api/client';
import type { RestaurantProfile } from '../types';

const COMMON_TIMEZONES = [
  'Asia/Kolkata',
  'Asia/Dubai',
  'Asia/Singapore',
  'Europe/London',
  'America/New_York',
  'America/Los_Angeles',
  'UTC',
];

export function OwnerProfilePage() {
  const [profile, setProfile] = useState<RestaurantProfile | null>(null);
  const [name, setName] = useState('');
  const [address, setAddress] = useState('');
  const [phone, setPhone] = useState('');
  const [openingHours, setOpeningHours] = useState('');
  const [timezone, setTimezone] = useState('Asia/Kolkata');
  const [dayResetTime, setDayResetTime] = useState('04:00');
  const [qrPreviewUrl, setQrPreviewUrl] = useState<string | null>(null);

  const [saving, setSaving] = useState(false);
  const [uploadingLogo, setUploadingLogo] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let objectUrl: string | null = null;

    api
      .getRestaurant()
      .then((data) => {
        setProfile(data);
        setName(data.name);
        setAddress(data.address ?? '');
        setPhone(data.phone ?? '');
        setOpeningHours(data.openingHours ?? '');
        setTimezone(data.timezone);
        setDayResetTime(data.dayResetTime.slice(0, 5));
        return api.downloadQrBlob();
      })
      .then((blob) => {
        objectUrl = URL.createObjectURL(blob);
        setQrPreviewUrl(objectUrl);
      })
      .catch((err) => {
        setError(err instanceof ApiError ? err.message : 'Failed to load profile');
      });

    return () => {
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, []);

  const handleSave = async (e: FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    setMessage(null);
    try {
      const updated = await api.updateRestaurant({
        name: name.trim(),
        address: address.trim() || null,
        phone: phone.trim() || null,
        openingHours: openingHours.trim() || null,
        timezone: timezone.trim(),
        dayResetTime: dayResetTime.length === 5 ? `${dayResetTime}:00` : dayResetTime,
      });
      setProfile(updated);
      setMessage('Profile updated.');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to save profile');
    } finally {
      setSaving(false);
    }
  };

  const handleLogoUpload = async (file: File | null) => {
    if (!file) return;
    setUploadingLogo(true);
    setError(null);
    setMessage(null);
    try {
      const updated = await api.uploadLogo(file);
      setProfile(updated);
      setMessage('Logo updated.');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to upload logo');
    } finally {
      setUploadingLogo(false);
    }
  };

  const handleDownloadQr = async () => {
    if (!profile) return;
    try {
      const blob = await api.downloadQrBlob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `livemenu-${profile.slug}-qr.png`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to download QR');
    }
  };

  if (!profile) {
    return (
      <div className="py-12 text-center text-sm text-stone-500">
        {error ? <p className="text-red-600">{error}</p> : 'Loading restaurant profile...'}
      </div>
    );
  }

  return (
    <div className="grid gap-6 md:grid-cols-5">
      <section className="rounded-xl border border-stone-200 bg-white p-5 md:col-span-3">
        <h1 className="text-xl font-bold text-stone-900">Restaurant Profile</h1>

        {error && (
          <div role="alert" className="mt-3 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
            {error}
          </div>
        )}
        {message && (
          <div role="status" className="mt-3 rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-800">
            {message}
          </div>
        )}

        <div className="mt-4 flex items-center gap-4">
          {profile.logoUrl ? (
            <img src={profile.logoUrl} alt={profile.name} className="h-16 w-16 rounded-xl object-cover border border-stone-200" />
          ) : (
            <div className="flex h-16 w-16 items-center justify-center rounded-xl bg-stone-100 text-xs text-stone-500">
              No logo
            </div>
          )}
          <div>
            <label className="inline-flex min-h-[40px] cursor-pointer items-center rounded-lg border border-stone-300 px-3 text-sm font-medium text-stone-800 hover:bg-stone-50">
              {uploadingLogo ? 'Uploading...' : 'Upload Logo'}
              <input
                type="file"
                accept="image/png,image/jpeg,image/webp"
                disabled={uploadingLogo}
                onChange={(e) => handleLogoUpload(e.target.files?.[0] ?? null)}
                className="sr-only"
              />
            </label>
            <p className="mt-1 text-xs text-stone-500">PNG, JPEG, or WebP · Max 2 MB</p>
          </div>
        </div>

        <form onSubmit={handleSave} className="mt-5 space-y-4">
          <div>
            <label className="block text-sm font-medium text-stone-700">Restaurant Name</label>
            <input
              type="text"
              required
              maxLength={150}
              value={name}
              onChange={(e) => setName(e.target.value)}
              className="mt-1 w-full rounded-lg border border-stone-300 px-3 py-2 text-sm"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-stone-700">Address</label>
            <textarea
              rows={2}
              maxLength={500}
              value={address}
              onChange={(e) => setAddress(e.target.value)}
              className="mt-1 w-full rounded-lg border border-stone-300 px-3 py-2 text-sm"
            />
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="block text-sm font-medium text-stone-700">Phone</label>
              <input
                type="text"
                maxLength={30}
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                className="mt-1 w-full rounded-lg border border-stone-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-stone-700">Opening Hours</label>
              <input
                type="text"
                maxLength={255}
                placeholder="11:00 AM - 11:00 PM"
                value={openingHours}
                onChange={(e) => setOpeningHours(e.target.value)}
                className="mt-1 w-full rounded-lg border border-stone-300 px-3 py-2 text-sm"
              />
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="block text-sm font-medium text-stone-700">Time Zone</label>
              <select
                value={COMMON_TIMEZONES.includes(timezone) ? timezone : 'custom'}
                onChange={(e) => {
                  if (e.target.value !== 'custom') setTimezone(e.target.value);
                }}
                className="mt-1 w-full rounded-lg border border-stone-300 px-3 py-2 text-sm"
              >
                {COMMON_TIMEZONES.map((tz) => (
                  <option key={tz} value={tz}>
                    {tz}
                  </option>
                ))}
                {!COMMON_TIMEZONES.includes(timezone) && <option value="custom">{timezone}</option>}
              </select>
            </div>
            <div>
              <label className="block text-sm font-medium text-stone-700">Day Reset Time</label>
              <input
                type="time"
                required
                value={dayResetTime}
                onChange={(e) => setDayResetTime(e.target.value)}
                className="mt-1 w-full rounded-lg border border-stone-300 px-3 py-2 text-sm"
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={saving}
            className="min-h-[44px] rounded-lg bg-stone-900 px-5 text-sm font-semibold text-white hover:bg-stone-800 disabled:opacity-50"
          >
            {saving ? 'Saving...' : 'Save Profile'}
          </button>
        </form>
      </section>

      <section className="rounded-xl border border-stone-200 bg-white p-5 md:col-span-2">
        <h2 className="text-lg font-bold text-stone-900">Permanent QR Code</h2>
        <p className="mt-1 text-xs text-stone-600">
          This URL and QR code stay permanent all year, even if you rename your restaurant.
        </p>

        <div className="mt-3 rounded-lg bg-stone-100 p-2.5 text-xs font-mono break-all text-stone-800">
          {profile.publicUrl}
        </div>

        <div className="mt-4 flex justify-center rounded-xl border border-stone-200 bg-white p-4">
          {qrPreviewUrl ? (
            <img src={qrPreviewUrl} alt="Permanent restaurant QR code" className="h-48 w-48" />
          ) : (
            <div className="flex h-48 w-48 items-center justify-center text-xs text-stone-400">
              Loading QR...
            </div>
          )}
        </div>

        <button
          type="button"
          onClick={handleDownloadQr}
          className="mt-4 min-h-[44px] w-full rounded-lg bg-stone-900 px-4 text-sm font-semibold text-white hover:bg-stone-800"
        >
          Download Printable PNG
        </button>
      </section>
    </div>
  );
}
