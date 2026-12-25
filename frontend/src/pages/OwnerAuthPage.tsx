import { FormEvent, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

export function OwnerAuthPage({ mode }: { mode: 'login' | 'register' }) {
  const isRegister = mode === 'register';
  const navigate = useNavigate();
  const { setSession } = useAuth();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [restaurantName, setRestaurantName] = useState('');
  const [inviteCode, setInviteCode] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const res = isRegister
        ? await api.register(email, password, restaurantName, inviteCode)
        : await api.login(email, password);
      setSession(res.token, res.ownerId, email.trim().toLowerCase(), res.slug);
      navigate('/owner/today');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Authentication failed');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-stone-50 px-4 py-8">
      <div className="w-full max-w-md rounded-2xl border border-stone-200 bg-white p-6 shadow-sm">
        <h1 className="text-2xl font-bold text-stone-900">LiveMenu</h1>
        <p className="mt-1 text-sm text-stone-600">
          {isRegister ? 'Create your restaurant menu in minutes.' : 'Sign in to manage your restaurant menu.'}
        </p>

        {error && (
          <div role="alert" className="mt-4 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          {isRegister && (
            <>
              <div>
                <label htmlFor="restaurantName" className="block text-sm font-medium text-stone-700">
                  Restaurant Name
                </label>
                <input
                  id="restaurantName"
                  type="text"
                  required
                  maxLength={150}
                  value={restaurantName}
                  onChange={(e) => setRestaurantName(e.target.value)}
                  placeholder="e.g. Spice Garden"
                  className="mt-1 w-full rounded-lg border border-stone-300 px-3 py-2.5 text-sm focus:border-stone-900 focus:outline-none"
                />
              </div>
              <div>
                <label htmlFor="inviteCode" className="block text-sm font-medium text-stone-700">
                  Invite Code
                </label>
                <input
                  id="inviteCode"
                  type="text"
                  required
                  maxLength={100}
                  value={inviteCode}
                  onChange={(e) => setInviteCode(e.target.value)}
                  placeholder="Enter your owner invite code"
                  className="mt-1 w-full rounded-lg border border-stone-300 px-3 py-2.5 text-sm focus:border-stone-900 focus:outline-none"
                />
              </div>
            </>
          )}

          <div>
            <label htmlFor="email" className="block text-sm font-medium text-stone-700">
              Email
            </label>
            <input
              id="email"
              type="email"
              required
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="owner@restaurant.com"
              className="mt-1 w-full rounded-lg border border-stone-300 px-3 py-2.5 text-sm focus:border-stone-900 focus:outline-none"
            />
          </div>

          <div>
            <div className="flex items-center justify-between">
              <label htmlFor="password" className="block text-sm font-medium text-stone-700">
                Password {isRegister && <span className="text-xs text-stone-500">(min 8 characters)</span>}
              </label>
              {!isRegister && (
                <Link to="/owner/forgot-password" className="text-xs font-medium text-stone-700 underline hover:text-stone-900">
                  Forgot password?
                </Link>
              )}
            </div>
            <input
              id="password"
              type="password"
              required
              minLength={isRegister ? 8 : 1}
              autoComplete={isRegister ? 'new-password' : 'current-password'}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="mt-1 w-full rounded-lg border border-stone-300 px-3 py-2.5 text-sm focus:border-stone-900 focus:outline-none"
            />
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="min-h-[44px] w-full rounded-lg bg-stone-900 px-4 text-sm font-semibold text-white hover:bg-stone-800 disabled:opacity-50"
          >
            {submitting
              ? isRegister
                ? 'Creating account...'
                : 'Signing in...'
              : isRegister
              ? 'Create Account'
              : 'Sign In'}
          </button>
        </form>

        <p className="mt-5 text-center text-sm text-stone-600">
          {isRegister ? (
            <>
              Already have an account?{' '}
              <Link to="/owner/login" className="font-semibold text-stone-900 underline">
                Sign in
              </Link>
            </>
          ) : (
            <>
              New restaurant?{' '}
              <Link to="/owner/register" className="font-semibold text-stone-900 underline">
                Register here
              </Link>
            </>
          )}
        </p>
      </div>
    </div>
  );
}
