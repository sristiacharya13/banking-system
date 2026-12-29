import { BankCard, gradient } from './ui.jsx';
import 'animate.css';

const animation = `
@keyframes swingIn {
  from { transform: rotate(90deg); opacity: 0; }
  40%  { opacity: 1; }
  to   { transform: rotate(0deg); opacity: 1; }
}
.card-in {
  transform-origin: right bottom;
  animation: swingIn 2.4s cubic-bezier(0.25, 0.8, 0.25, 1) both;
  will-change: transform, opacity;
}
@media (prefers-reduced-motion: reduce) { .card-in { animation: none; } }
`;

// listed from back to front, so the back card arrives first
const cards = [
  { position: 'left-4 top-4 -rotate-[28deg]', shade: 'brightness-50', number: '7312', delay: '2s' },
  { position: 'left-10 top-20 -rotate-[20deg]', shade: 'brightness-75', number: '7384', delay: '2.5s' },
  { position: 'left-16 top-40 -rotate-[12deg]', shade: '', number: '2781', delay: '3s' },
];

export default function SignInPage({ denied }) {
  return (
    <div className="min-h-screen w-full overflow-hidden bg-[#08070b] bg-[radial-gradient(circle_at_70%_50%,rgba(168,85,247,0.18)_0%,transparent_50%)] text-white">
      <style>{animation}</style>

      <div className="flex min-h-screen flex-col items-center justify-center gap-8 px-6 py-10 lg:flex-row lg:gap-10">
        <div className="text-center lg:text-left">
          <h1 style={{ animationDuration: '2s' }} className="animate__animated animate__bounceInUp text-5xl font-medium leading-[1.05] tracking-tight sm:text-7xl xl:text-8xl">
            Effortless<br />Bank<br />Simplified
          </h1>
          <p className="mx-auto mt-8 max-w-md text-lg leading-relaxed text-neutral-400 lg:mx-0">
            Experience seamless financial management that makes managing your finances easy and intuitive
          </p>

          {denied && <p className="mt-6 text-red-400">This account is not authorised.</p>}

          <a href="/oauth2/authorization/google"
            className={`${gradient} mt-10 inline-flex items-center gap-4 rounded-full py-3 pl-3 pr-10 text-lg font-semibold text-white shadow-xl shadow-purple-600/30 transition hover:scale-[1.03]`}>
            <span className="flex h-11 w-11 items-center justify-center rounded-full bg-white">
              <svg className="h-5 w-5" viewBox="0 0 24 24" aria-hidden="true">
                <path fill="#4285F4" d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.66-5.17 3.66-9.17z" />
                <path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.13 0-5.78-2.11-6.73-4.96H1.18v3.15C3.17 21.31 7.23 24 12 24z" />
                <path fill="#FBBC05" d="M5.27 14.24c-.25-.72-.38-1.49-.38-2.24s.13-1.52.38-2.24V6.61H1.18C.43 8.13 0 9.83 0 12s.43 3.87 1.18 5.39l4.09-3.15z" />
                <path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.23 0 3.17 2.69 1.18 6.61l4.09 3.15c.95-2.85 3.6-4.96 6.73-4.96z" />
              </svg>
            </span>
            Sign In With Google
          </a>
        </div>

        <div className="relative order-first h-[18rem] w-full shrink-0 sm:h-[30rem] lg:order-none lg:w-[30rem]"
          aria-hidden="true">
          <div className="absolute left-1/2 top-0 h-[30rem] w-[30rem] origin-top -translate-x-1/2 scale-[0.6] sm:scale-100">
            {cards.map((c) => (
              <div key={c.number} className={`absolute w-96 ${c.position}`}>
                <div className="card-in" style={{ animationDelay: c.delay }}>
                  <div className={c.shade}>
                    <BankCard number={`•••• •••• •••• ${c.number}`} name="Melina Noble"
                      expiry="2031-12-31" float={false} />
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}