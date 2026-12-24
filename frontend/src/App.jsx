import { useEffect, useState } from 'react';

export default function App() {
  const [me, setMe] = useState(undefined);
  const denied = window.location.search.includes('error');

  useEffect(() => {
    fetch('/api/me')
      .then((res) => (res.ok ? res.json() : null))
      .then(setMe)
      .catch(() => setMe(null));
  }, []);

  async function logout() {
    const token = document.cookie.match(/XSRF-TOKEN=([^;]+)/)?.[1];
    await fetch('/logout', { method: 'POST', headers: { 'X-XSRF-TOKEN': token } });
    window.location.assign('/');
  }

  if (me === undefined) return <p>Loading...</p>;

  if (!me) {
    return (
      <main>
        {denied && <p>This account is not authorised.</p>}
        <a href="/oauth2/authorization/google">Sign in with Google</a>
      </main>
    );
  }

  return (
    <main>
      <h1>Welcome, {me.email}</h1>
      <p>Roles: {me.roles.join(', ')}</p>
      <button onClick={logout}>Logout</button>
    </main>
  );
}