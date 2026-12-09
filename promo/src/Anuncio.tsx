import React from 'react';
import { AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig, Easing } from 'remotion';

/* Anuncio de Martos (38 s, 1080x1920): negro, puntos flotando, frases grandes y la isla de verdad
   moviéndose en un móvil Android: música, carga, temporizador, grabadora, mensajes, dos a la vez,
   personalización y los 8 estilos de volumen. */

const FONT = '"Inter Display", Inter, system-ui, sans-serif';
const DP = 1.46; // px de vídeo por dp del móvil
const M_PATH =
  'M31,75V35.5a2.5,2.5 0,0 1,4.3,-1.8L54,54.5l18.7,-20.8a2.5,2.5 0,0 1,4.3,1.8V75a2,2 0,0 1,-2,2h-8a2,2 0,0 1,-2,-2V56.2l-9.3,10.6a2.3,2.3 0,0 1,-3.4,0L43,56.2V75a2,2 0,0 1,-2,2h-8a2,2 0,0 1,-2,-2z';
const GREEN = '#4ade80', ORANGE = '#ff9f43', RED = '#ff5a5f', VIOLET = '#a99cff';

const clamp = { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' } as const;
const lerp = (a: number, b: number, t: number) => a + (b - a) * t;
const mixHex = (a: string, b: string, t: number) => {
  const p = (h: string) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16));
  const [x, y] = [p(a), p(b)];
  return `rgb(${x.map((v, i) => Math.round(lerp(v, y[i], t))).join(',')})`;
};
const clock = (sec: number) => `${String(Math.floor(sec / 60)).padStart(2, '0')}:${String(Math.floor(sec % 60)).padStart(2, '0')}`;

/* ---------- fondo: puntos flotando y un halo que cambia de color con la escena ---------- */
const DOTS = Array.from({ length: 110 }, (_, i) => {
  let s = (i + 1) * 9301 + 49297;
  const r = () => ((s = (s * 16807) % 2147483647) / 2147483647);
  return { x: r() * 1080, y: r() * 1920, z: 0.3 + r() * 0.7, ph: r() * Math.PI * 2, sp: 0.2 + r() * 0.6 };
});
const Backdrop: React.FC<{ glow: string }> = ({ glow }) => {
  const f = useCurrentFrame();
  return (
    <AbsoluteFill>
      <div style={{ position: 'absolute', left: -300, top: 300 + Math.sin(f / 80) * 60, width: 1700, height: 1300, borderRadius: '50%',
        background: `radial-gradient(closest-side, ${glow}, transparent)`, opacity: 0.22 }} />
      <svg width={1080} height={1920} style={{ position: 'absolute' }}>
        {DOTS.map((d, i) => {
          const y = (((d.y - f * d.sp * d.z * 1.6) % 1920) + 1920) % 1920;
          const x = d.x + Math.sin(f / 50 + d.ph) * 14 * d.z;
          const tw = 0.35 + 0.65 * (0.5 + 0.5 * Math.sin(f / 22 + d.ph));
          return <circle key={i} cx={x} cy={y} r={1.2 + d.z * 2.4} fill="#fff" opacity={0.1 + 0.45 * d.z * tw} />;
        })}
      </svg>
    </AbsoluteFill>
  );
};

/* ---------- textos: entran palabra a palabra, desenfocados ---------- */
const Words: React.FC<{ text: string; from: number; to: number; y: number; size?: number; weight?: number; color?: string }> = ({
  text, from, to, y, size = 120, weight = 650, color = '#fff',
}) => {
  const f = useCurrentFrame();
  const out = interpolate(f, [to - 12, to], [1, 0], clamp);
  return (
    <div style={{ position: 'absolute', top: y, width: '100%', display: 'flex', justifyContent: 'center', flexWrap: 'wrap', gap: `0 ${size * 0.26}px`,
      padding: '0 60px', fontFamily: FONT, fontWeight: weight, fontSize: size, letterSpacing: '-0.04em', lineHeight: 1.04, color, opacity: out }}>
      {text.split(' ').map((w, i) => {
        const t = from + i * 5;
        const a = interpolate(f, [t, t + 12], [0, 1], clamp);
        const dy = interpolate(f, [t, t + 18], [50, 0], { ...clamp, easing: Easing.out(Easing.cubic) });
        return <span key={i} style={{ opacity: a, transform: `translateY(${dy}px)`, filter: `blur(${(1 - a) * 14}px)`, display: 'inline-block' }}>{w}</span>;
      })}
    </div>
  );
};

/* ---------- iconos ---------- */
const Bolt: React.FC<{ s: number; c: string }> = ({ s, c }) => (
  <svg width={s} height={s} viewBox="0 0 24 24"><path fill={c} d="M13.2 2 4.8 13.4h5.6L9.6 22l8.6-11.6h-5.7z" /></svg>
);
const TimerIcon: React.FC<{ s: number; c: string; a: number }> = ({ s, c, a }) => (
  <svg width={s} height={s} viewBox="0 0 24 24"><circle cx={12} cy={13} r={8} fill="none" stroke={c} strokeWidth={2.4} />
    <path d="M9.5 2.5h5" stroke={c} strokeWidth={2.4} strokeLinecap="round" />
    <path d={`M12 13 L${12 + 5 * Math.sin(a)} ${13 - 5 * Math.cos(a)}`} stroke={c} strokeWidth={2.4} strokeLinecap="round" /></svg>
);
const Chat: React.FC<{ s: number }> = ({ s }) => (
  <div style={{ width: s, height: s, borderRadius: s * 0.3, background: '#2bb673', display: 'grid', placeItems: 'center', flex: 'none' }}>
    <svg width={s * 0.56} height={s * 0.56} viewBox="0 0 24 24"><path fill="#fff" d="M4 5.5A2.5 2.5 0 0 1 6.5 3h11A2.5 2.5 0 0 1 20 5.5v8a2.5 2.5 0 0 1-2.5 2.5H10l-4.6 3.6c-.6.5-1.4 0-1.4-.7z" /></svg>
  </div>
);
const Note: React.FC<{ s: number; c: string }> = ({ s, c }) => (
  <svg width={s} height={s} viewBox="0 0 24 24"><path fill={c} d="M18 3v11.2a3.3 3.3 0 1 1-2-3V7.4L10 8.8v7.4a3.3 3.3 0 1 1-2-3V5.4z" /></svg>
);

/* ---------- piezas de la isla ---------- */
const Eq: React.FC<{ color?: string; scale?: number }> = ({ color = '#fff', scale = 1 }) => {
  const f = useCurrentFrame();
  return (
    <div style={{ display: 'flex', gap: 4 * scale, alignItems: 'flex-end', height: 22 * scale }}>
      {[0, 1, 2, 3].map((i) => (
        <div key={i} style={{ width: 5 * scale, borderRadius: 3, background: color, height: (6 + 16 * (0.5 + 0.5 * Math.sin(f / 4 + i * 1.7))) * scale }} />
      ))}
    </div>
  );
};
const Art: React.FC<{ s: number; r: number }> = ({ s, r }) => (
  <div style={{ width: s, height: s, borderRadius: r, flex: 'none', background: 'radial-gradient(circle at 30% 25%,#ffd27a,transparent 45%),linear-gradient(135deg,#ff7a59,#c2418a 55%,#5b3cc4)' }} />
);
const Battery: React.FC<{ level: number; s?: number }> = ({ level, s = 1 }) => (
  <div style={{ display: 'flex', alignItems: 'center', gap: 4 * s }}>
    <Bolt s={18 * s} c={GREEN} />
    <div style={{ position: 'relative', width: 34 * s, height: 17 * s, borderRadius: 5 * s, border: `${2 * s}px solid #ffffff6a`, padding: 2 * s }}>
      <div style={{ width: `${level * 100}%`, height: '100%', borderRadius: 3 * s, background: GREEN }} />
      <div style={{ position: 'absolute', right: -6 * s, top: 4 * s, width: 3 * s, height: 6 * s, borderRadius: 2, background: '#ffffff6a' }} />
    </div>
  </div>
);
const Wave: React.FC<{ color: string }> = ({ color }) => {
  const f = useCurrentFrame();
  return (
    <div style={{ display: 'flex', gap: 3, alignItems: 'center', height: 26 }}>
      {Array.from({ length: 7 }, (_, i) => (
        <div key={i} style={{ width: 4, borderRadius: 2, background: color, height: 5 + 20 * Math.abs(Math.sin(f / 5 + i * 0.9) * Math.cos(f / 11 + i)) }} />
      ))}
    </div>
  );
};

type Kind = 'idle' | 'music' | 'musicOpen' | 'charge' | 'chargeOpen' | 'timer' | 'rec' | 'msg';
type St = { at: number; w: number; h: number; r: number; color: string; kind: Kind };

const islandAt = (f: number, fps: number, track: St[]) => {
  let i = 0;
  while (i + 1 < track.length && track[i + 1].at <= f) i++;
  const cur = track[i], prev = track[Math.max(0, i - 1)];
  const growing = cur.w * cur.h >= prev.w * prev.h;
  // Abre con rebote; cierra suave, sin rebotar (como la app).
  const cfg = growing ? { damping: 13, stiffness: 140, mass: 0.9 } : { damping: 26, stiffness: 170, mass: 1 };
  const t = i === 0 ? 1 : spring({ frame: f - cur.at, fps, config: cfg });
  const fade = i === 0 ? 1 : interpolate(f - cur.at, [3, 12], [0, 1], clamp);
  return { w: lerp(prev.w, cur.w, t), h: lerp(prev.h, cur.h, t), r: Math.max(0, lerp(prev.r, cur.r, t)), color: mixHex(prev.color, cur.color, Math.min(1, t)), kind: cur.kind, fade };
};

const IslandContent: React.FC<{ kind: Kind; w: number; h: number; fade: number; t0: number }> = ({ kind, w, h, fade, t0 }) => {
  const f = useCurrentFrame();
  const side = { width: (w - 34 * DP) / 2, display: 'flex', alignItems: 'center' } as const;
  const txt = { fontFamily: FONT, fontWeight: 650, fontSize: 17 * DP, fontVariantNumeric: 'tabular-nums' } as const;
  const sec = (f - t0) / 30;
  const open = { position: 'absolute', inset: 0, padding: `${46 * DP}px ${22 * DP}px 0`, opacity: fade, display: 'flex', flexDirection: 'column', gap: 16 * DP } as const;
  if (kind === 'musicOpen') {
    const btn = (size: number, bg: string, d: React.ReactNode) => <div style={{ width: size, height: size, borderRadius: size, background: bg, display: 'grid', placeItems: 'center' }}>{d}</div>;
    return (
      <div style={open}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 16 * DP }}>
          <Art s={60 * DP} r={16 * DP} />
          <div style={{ flex: 1, fontFamily: FONT }}>
            <div style={{ color: '#fff', fontSize: 17 * DP, fontWeight: 650 }}>Noches de verano</div>
            <div style={{ color: '#9a9aa2', fontSize: 14 * DP }}>Lo-fi para concentrarse</div>
          </div>
          <Eq scale={1.3} />
        </div>
        <div style={{ height: 5 * DP, borderRadius: 9, background: '#ffffff30' }}><div style={{ height: '100%', width: `${34 + sec * 3}%`, borderRadius: 9, background: '#fff' }} /></div>
        <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', gap: 24 * DP }}>
          {btn(48 * DP, '#ffffff24', <svg width={24 * DP} height={24 * DP} viewBox="0 0 24 24"><path fill="#fff" d="M21.5 7.3v9.4a1.3 1.3 0 0 1-2 1.1l-6.9-4.7a1.3 1.3 0 0 1 0-2.2l6.9-4.7a1.3 1.3 0 0 1 2 1.1zM12.2 7.3v9.4a1.3 1.3 0 0 1-2 1.1l-6.9-4.7a1.3 1.3 0 0 1 0-2.2l6.9-4.7a1.3 1.3 0 0 1 2 1.1z" /></svg>)}
          {btn(58 * DP, '#fff', <svg width={29 * DP} height={29 * DP} viewBox="0 0 24 24"><path fill="#000" d="M6.8 4h2.9a1.8 1.8 0 0 1 1.8 1.8v12.4a1.8 1.8 0 0 1-1.8 1.8H6.8A1.8 1.8 0 0 1 5 18.2V5.8A1.8 1.8 0 0 1 6.8 4zM14.3 4h2.9A1.8 1.8 0 0 1 19 5.8v12.4a1.8 1.8 0 0 1-1.8 1.8h-2.9a1.8 1.8 0 0 1-1.8-1.8V5.8A1.8 1.8 0 0 1 14.3 4z" /></svg>)}
          {btn(48 * DP, '#ffffff24', <svg width={24 * DP} height={24 * DP} viewBox="0 0 24 24"><path fill="#fff" d="M2.5 7.3v9.4a1.3 1.3 0 0 0 2 1.1l6.9-4.7a1.3 1.3 0 0 0 0-2.2L4.5 6.2a1.3 1.3 0 0 0-2 1.1zM11.8 7.3v9.4a1.3 1.3 0 0 0 2 1.1l6.9-4.7a1.3 1.3 0 0 0 0-2.2l-6.9-4.7a1.3 1.3 0 0 0-2 1.1z" /></svg>)}
        </div>
      </div>
    );
  }
  if (kind === 'chargeOpen') {
    const pct = Math.min(100, Math.round(84 + sec * 1.2));
    const shine = ((f - t0) % 50) / 50;
    return (
      <div style={open}>
        <div style={{ display: 'flex', alignItems: 'center', fontFamily: FONT }}>
          <div style={{ flex: 1 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#fff', fontSize: 17 * DP, fontWeight: 650 }}><Bolt s={17 * DP} c={GREEN} />Cargando</div>
            <div style={{ color: '#9a9aa2', fontSize: 14 * DP }}>Lleno en 33 min</div>
          </div>
          <div style={{ color: '#fff', fontWeight: 700, fontSize: 40 * DP, letterSpacing: '-0.03em', fontVariantNumeric: 'tabular-nums' }}>{pct}<span style={{ color: GREEN, fontSize: 19 * DP }}>%</span></div>
        </div>
        <div style={{ position: 'relative', height: 14 * DP, borderRadius: 99, background: '#ffffff1f', overflow: 'hidden' }}>
          <div style={{ position: 'absolute', inset: 0, width: `${pct}%`, borderRadius: 99, background: `linear-gradient(90deg,${GREEN}88,${GREEN})`, overflow: 'hidden' }}>
            <div style={{ position: 'absolute', top: 0, bottom: 0, left: `${shine * 140 - 30}%`, width: '25%', background: 'linear-gradient(90deg,transparent,#ffffff80,transparent)' }} />
          </div>
        </div>
      </div>
    );
  }
  let inner: React.ReactNode = null;
  if (kind === 'music') inner = <><div style={side}><Art s={h - 16} r={8} /></div><div style={{ ...side, justifyContent: 'flex-end' }}><Eq /></div></>;
  if (kind === 'charge') inner = <><div style={side}><Battery level={0.84} /></div><div style={{ ...side, justifyContent: 'flex-end', color: GREEN, ...txt }}>84%</div></>;
  if (kind === 'timer') inner = <><div style={side}><TimerIcon s={22 * DP * 0.85} c={ORANGE} a={sec * 2} /></div><div style={{ ...side, justifyContent: 'flex-end', color: ORANGE, ...txt }}>{clock(Math.max(0, 252 - sec))}</div></>;
  if (kind === 'rec') inner = <><div style={side}><Wave color={RED} /></div><div style={{ ...side, justifyContent: 'flex-end', color: RED, ...txt }}>{clock(14 + sec)}</div></>;
  if (kind === 'msg') inner = <><div style={side}><Chat s={h - 12} /></div><div style={{ ...side, justifyContent: 'flex-end', color: '#fff', ...txt }}>Lucía</div></>;
  return <div style={{ position: 'absolute', inset: 0, display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '0 14px', opacity: fade }}>{inner}</div>;
};

/* ---------- el móvil (Android genérico, cámara centrada) ---------- */
const PW = 620, PH = 1300, CAM_Y = 34;
const Phone: React.FC<{ track: St[]; bubble?: { kind: 'charge' | 'music'; at: number }; tap?: number; noStatus?: boolean; children?: React.ReactNode }> = ({ track, bubble, tap, noStatus, children }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const isl = islandAt(f, fps, track);
  const t0 = [...track].reverse().find((s) => s.at <= f)?.at ?? 0;
  const openTop = isl.kind === 'musicOpen' || isl.kind === 'chargeOpen';
  const b = bubble ? spring({ frame: f - bubble.at, fps, config: { damping: 12, stiffness: 150 } }) : 0;
  const bs = 26 * DP;
  const ripple = tap !== undefined ? interpolate(f - tap, [0, 18], [0, 1], clamp) : 0;
  return (
    <div style={{ position: 'relative', width: PW, height: PH, borderRadius: 92, background: 'linear-gradient(150deg,#34363c,#121316 45%,#24262b)', padding: 14,
      boxShadow: '0 80px 160px -50px rgba(0,0,0,.9), inset 0 0 0 2px #45484f, inset 0 0 0 5px #0b0c0e' }}>
      <div style={{ position: 'absolute', right: -6, top: 300, width: 6, height: 120, borderRadius: 4, background: '#2b2d32' }} />
      <div style={{ position: 'absolute', right: -6, top: 460, width: 6, height: 70, borderRadius: 4, background: '#2b2d32' }} />
      <div style={{ position: 'relative', width: '100%', height: '100%', borderRadius: 80, overflow: 'hidden',
        background: 'radial-gradient(120% 60% at 15% 5%,#2f4a7a 0,transparent 55%),radial-gradient(100% 70% at 95% 90%,#7a3358 0,transparent 60%),linear-gradient(165deg,#10162a,#1b1224)' }}>
        <div style={{ position: 'absolute', top: 18, left: 44, right: 44, opacity: noStatus ? 0 : 1, display: 'flex', justifyContent: 'space-between', color: '#fff', fontFamily: FONT, fontWeight: 600, fontSize: 26 }}>
          <span>12:30</span><span style={{ opacity: 0.9 }}>5G · 84%</span>
        </div>
        <div style={{ position: 'absolute', top: 230, width: '100%', textAlign: 'center', color: '#fff', fontFamily: FONT, fontWeight: 300, fontSize: 190, letterSpacing: '-0.04em', lineHeight: 1 }}>12:30</div>
        <div style={{ position: 'absolute', top: 440, width: '100%', textAlign: 'center', color: '#ffffffcc', fontFamily: FONT, fontSize: 34 }}>martes, 9 de diciembre</div>
        <div style={{ position: 'absolute', left: '50%', top: CAM_Y - (openTop ? 15 * DP : isl.h / 2), transform: `translateX(calc(-50% - ${b * (bs / 2 + 4)}px))`,
          width: isl.w, height: isl.h, borderRadius: isl.r, background: isl.color, overflow: 'hidden', boxShadow: '0 10px 30px rgba(0,0,0,.35)' }}>
          <IslandContent kind={isl.kind} w={isl.w} h={isl.h} fade={isl.fade} t0={t0} />
        </div>
        {bubble && (
          <div style={{ position: 'absolute', left: '50%', top: CAM_Y - bs / 2, marginLeft: -bs / 2, transform: `translateX(${isl.w / 2 + 4 - b * (bs / 2 + 4) + bs / 2}px) scale(${b})`,
            width: bs, height: bs, borderRadius: bs, background: '#000', display: 'grid', placeItems: 'center' }}>
            {bubble.kind === 'charge' ? <Bolt s={bs * 0.55} c={GREEN} /> : <Note s={bs * 0.55} c={VIOLET} />}
          </div>
        )}
        <div style={{ position: 'absolute', left: '50%', top: CAM_Y - 13, width: 26, height: 26, marginLeft: -13, borderRadius: 13, background: 'radial-gradient(circle at 40% 40%,#2b3446,#04050a 62%)',
          transform: `translateX(${-b * (bs / 2 + 4)}px)`, opacity: isl.kind === 'idle' ? 1 : 0.9 }} />
        {ripple > 0 && ripple < 1 && (
          <div style={{ position: 'absolute', left: '50%', top: CAM_Y, width: 160, height: 160, marginLeft: -80, marginTop: -80, borderRadius: 160,
            border: '4px solid #fff', transform: `scale(${0.3 + ripple})`, opacity: 1 - ripple }} />
        )}
        {children}
        <div style={{ position: 'absolute', bottom: 22, left: '50%', width: 200, height: 8, marginLeft: -100, borderRadius: 8, background: '#ffffffb0' }} />
      </div>
    </div>
  );
};

const idle = (at: number): St => ({ at, w: 84 * DP, h: 30 * DP, r: 15 * DP, color: '#000000', kind: 'idle' });
const compact = (at: number, kind: Kind): St => ({ at, w: 160 * DP, h: 30 * DP, r: 15 * DP, color: '#000000', kind });
const expanded = (at: number, kind: Kind, h: number): St => ({ at, w: 382 * DP, h: h * DP, r: 38 * DP, color: '#000000', kind });

/* El móvil con un leve giro 3D que respira. */
const Stage: React.FC<{ y: number; scale: number; children: React.ReactNode }> = ({ y, scale, children }) => {
  const f = useCurrentFrame();
  return (
    <div style={{ position: 'absolute', left: (1080 - PW) / 2, top: y, perspective: 2600, transform: `scale(${scale})`, transformOrigin: '50% 0' }}>
      <div style={{ transform: `rotateY(${Math.sin(f / 70) * 7}deg) rotateX(${4 + Math.sin(f / 90) * 2}deg)` }}>{children}</div>
    </div>
  );
};

/* ---------- los 8 estilos de volumen ---------- */
const STYLES = ['Isla', 'Píldora', 'Línea', 'Tarjeta', 'Anillo', 'Segmentos', 'Abajo', 'Neón'] as const;
const COLORS = ['#ffffff', '#ffffff', '#8b7cff', '#4da3ff', '#3ddc84', '#ff9f43', '#ff5c8a', '#22d3ee'];
const VolStyle: React.FC<{ i: number; level: number }> = ({ i, level }) => {
  const c = COLORS[i], st = STYLES[i];
  const box = { width: 230, height: 300, display: 'grid', placeItems: 'center' } as const;
  const pct = Math.round(level * 100);
  const ring = '0 0 0 2px #ffffff22';
  if (st === 'Isla') return <div style={box}><div style={{ width: 210, height: 56, borderRadius: 28, background: '#000', display: 'flex', alignItems: 'center', gap: 12, padding: '0 16px', boxShadow: ring }}>
    <Note s={24} c="#fff" /><div style={{ flex: 1, height: 10, borderRadius: 9, background: '#ffffff30' }}><div style={{ width: `${pct}%`, height: '100%', borderRadius: 9, background: c }} /></div></div></div>;
  if (st === 'Abajo') return <div style={box}><div style={{ width: 216, height: 64, borderRadius: 22, background: '#000', padding: 14, boxShadow: ring, display: 'flex', alignItems: 'center', gap: 10 }}>
    <div style={{ flex: 1, height: 12, borderRadius: 9, background: '#ffffff30' }}><div style={{ width: `${pct}%`, height: '100%', borderRadius: 9, background: c }} /></div>
    <span style={{ color: '#fff', fontFamily: FONT, fontWeight: 600, fontSize: 22, width: 34, fontVariantNumeric: 'tabular-nums' }}>{pct}</span></div></div>;
  if (st === 'Anillo') {
    const r = 70, len = 2 * Math.PI * r * 0.75;
    return <div style={box}><div style={{ width: 180, height: 180, borderRadius: 90, background: '#000', display: 'grid', placeItems: 'center', position: 'relative', boxShadow: ring }}>
      <svg width={160} height={160} style={{ position: 'absolute', left: 10, top: 10, transform: 'rotate(135deg)' }}>
        <circle cx={80} cy={80} r={r} fill="none" stroke="#ffffff26" strokeWidth={14} strokeLinecap="round" strokeDasharray={`${len} 999`} />
        <circle cx={80} cy={80} r={r} fill="none" stroke={c} strokeWidth={14} strokeLinecap="round" strokeDasharray={`${len * level} 999`} />
      </svg><div style={{ color: '#fff', fontFamily: FONT, fontWeight: 700, fontSize: 40, fontVariantNumeric: 'tabular-nums' }}>{pct}</div></div></div>;
  }
  if (st === 'Segmentos') {
    const n = 12, lit = Math.round(level * n);
    return <div style={box}><div style={{ background: '#000', borderRadius: 24, padding: 12, display: 'flex', flexDirection: 'column-reverse', gap: 5, height: 270, boxShadow: ring }}>
      {Array.from({ length: n }, (_, k) => <div key={k} style={{ flex: 1, width: 34, borderRadius: 7, background: k < lit ? c : '#ffffff22' }} />)}</div></div>;
  }
  if (st === 'Línea' || st === 'Neón') {
    const neon = st === 'Neón';
    return <div style={box}><div style={{ position: 'relative', width: 16, height: 260, borderRadius: 16, background: neon ? c + '30' : '#000', boxShadow: neon ? 'none' : ring }}>
      <div style={{ position: 'absolute', bottom: 0, width: '100%', height: `${pct}%`, borderRadius: 16, background: c, boxShadow: neon ? `0 0 18px ${c},0 0 48px ${c}` : 'none' }} /></div></div>;
  }
  if (st === 'Tarjeta') return <div style={box}><div style={{ background: '#000', borderRadius: 30, padding: 18, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 12, boxShadow: ring }}>
    <div style={{ position: 'relative', width: 16, height: 190, borderRadius: 16, background: '#ffffff22', overflow: 'hidden' }}><div style={{ position: 'absolute', bottom: 0, width: '100%', height: `${pct}%`, background: c }} /></div>
    <div style={{ color: '#fff', fontFamily: FONT, fontWeight: 600, fontSize: 24, fontVariantNumeric: 'tabular-nums' }}>{pct}%</div></div></div>;
  return <div style={box}><div style={{ position: 'relative', width: 66, height: 270, borderRadius: 33, background: '#000', overflow: 'hidden', boxShadow: ring }}>
    <div style={{ position: 'absolute', bottom: 0, width: '100%', height: `${pct}%`, background: c }} />
    <div style={{ position: 'absolute', top: 14, width: '100%', textAlign: 'center', color: level > 0.88 ? '#000' : '#fff', fontFamily: FONT, fontWeight: 600, fontSize: 20 }}>{pct}</div></div></div>;
};

/* ---------- escenas ---------- */
const Intro: React.FC = () => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  // La cámara se estira en isla y la isla se convierte en el logo.
  const stretch = spring({ frame: f - 14, fps, config: { damping: 12, stiffness: 120 } });
  const toLogo = spring({ frame: f - 44, fps, config: { damping: 14, stiffness: 110 } });
  const w = lerp(lerp(34, 300, stretch), 300, toLogo);
  const h = lerp(lerp(34, 92, stretch), 300, toLogo);
  const out = interpolate(f, [88, 104], [1, 0], clamp);
  return (
    <AbsoluteFill style={{ opacity: out }}>
      <div style={{ position: 'absolute', left: 540 - w / 2, top: 760 - h / 2, width: w, height: h, borderRadius: lerp(h / 2, 72, toLogo), background: '#000',
        boxShadow: `0 0 0 ${lerp(1, 2, toLogo)}px #ffffff26, 0 0 ${lerp(0, 160, toLogo)}px ${lerp(0, 10, toLogo)}px #7c6cff40`, display: 'grid', placeItems: 'center' }}>
        <svg width={260} height={260} viewBox="0 0 108 108" style={{ opacity: toLogo, transform: `scale(${lerp(0.6, 1, toLogo)})` }}><path d={M_PATH} fill="#fff" transform="translate(0,-1)" /></svg>
        <div style={{ position: 'absolute', width: 34, height: 34, borderRadius: 17, background: 'radial-gradient(circle at 40% 40%,#3a4660,#04050a 62%)', opacity: 1 - toLogo }} />
      </div>
      <Words text="Martos" from={56} to={106} y={1000} size={130} />
    </AbsoluteFill>
  );
};

const Showcase: React.FC<{ start: number }> = ({ start }) => {
  const f = useCurrentFrame() - start;
  const { fps } = useVideoConfig();
  const rise = spring({ frame: f, fps, config: { damping: 17, stiffness: 60 } });
  const s = start;
  const track: St[] = [idle(s), compact(s + 34, 'music'), expanded(s + 76, 'musicOpen', 210), compact(s + 128, 'music'),
    compact(s + 150, 'charge'), expanded(s + 172, 'chargeOpen', 132), compact(s + 214, 'charge'),
    compact(s + 234, 'timer'), compact(s + 268, 'rec'), compact(s + 300, 'msg')];
  const caps: [string, string, number, number][] = [
    ['Música.', '#fff', 36, 128], ['Carga.', GREEN, 150, 232], ['Temporizador.', ORANGE, 234, 266], ['Grabadora.', RED, 268, 298], ['Mensajes.', '#fff', 300, 330]];
  return (
    <AbsoluteFill>
      <Words text="Tu Android." from={s - 8} to={s + 34} y={140} />
      <Words text="Ahora con isla." from={s + 8} to={s + 34} y={280} size={96} weight={500} color="#b9b9c4" />
      {caps.map(([t, c, a, b]) => <Words key={t} text={t} from={s + a} to={s + b} y={170} size={128} color={c} />)}
      <Stage y={lerp(1950, 430, rise)} scale={1.42}><Phone track={track} tap={s + 66} /></Stage>
    </AbsoluteFill>
  );
};

const TwoAtOnce: React.FC<{ start: number }> = ({ start }) => {
  const f = useCurrentFrame() - start;
  const { fps } = useVideoConfig();
  const zoom = spring({ frame: f, fps, config: { damping: 18, stiffness: 70 } });
  const s = start;
  const swapped = f >= 70;
  const track: St[] = [compact(s, 'music'), compact(s + 70, 'charge')];
  return (
    <AbsoluteFill>
      <Words text="Dos cosas" from={s} to={s + 150} y={150} />
      <Words text="a la vez." from={s + 6} to={s + 150} y={290} color="#b9b9c4" weight={500} />
      <Stage y={lerp(520, 600, zoom)} scale={lerp(1.6, 2.1, zoom)}>
        <Phone noStatus track={track} bubble={{ kind: swapped ? 'music' : 'charge', at: swapped ? s + 76 : s + 22 }} tap={s + 62} />
      </Stage>
      <div style={{ position: 'absolute', top: 440, width: '100%', textAlign: 'center', color: '#9a9aa6', fontFamily: FONT, fontSize: 40, opacity: interpolate(f, [30, 44, 140, 150], [0, 1, 1, 0], clamp) }}>
        Toca la burbuja para cambiar
      </div>
    </AbsoluteFill>
  );
};

const Customize: React.FC<{ start: number }> = ({ start }) => {
  const f = useCurrentFrame() - start;
  const { fps } = useVideoConfig();
  const looks: [number, number, number, string][] = [[160, 30, 15, '#000000'], [196, 36, 18, '#221a4a'], [130, 26, 5, '#0c2b3e'], [176, 40, 20, '#3a1222'], [150, 30, 9, '#0f2a1d'], [160, 30, 15, '#000000']];
  const track: St[] = looks.map(([w, h, r, c], i) => ({ at: start + 10 + i * 24, w: w * DP, h: h * DP, r: r * DP, color: c, kind: 'music' as Kind }));
  const k = Math.min(looks.length - 1, Math.max(0, Math.floor((f - 10) / 24)));
  const card = spring({ frame: f - 6, fps, config: { damping: 16, stiffness: 90 } });
  const ease = spring({ frame: (f - 10) % 24, fps, config: { damping: 14 } });
  const prevK = Math.max(0, k - 1);
  const v = (sel: (l: [number, number, number, string]) => number) => lerp(sel(looks[prevK]), sel(looks[k]), k === 0 ? 1 : ease);
  const sw = ['#000000', '#221a4a', '#0c2b3e', '#3a1222', '#0f2a1d'];
  const slider = (label: string, x: number) => (
    <div style={{ display: 'grid', gridTemplateColumns: '190px 1fr', alignItems: 'center', gap: 24 }}>
      <span style={{ color: '#d6d6de', fontSize: 34 }}>{label}</span>
      <div style={{ position: 'relative', height: 12, borderRadius: 9, background: '#ffffff26' }}>
        <div style={{ width: `${x * 100}%`, height: '100%', borderRadius: 9, background: '#fff' }} />
        <div style={{ position: 'absolute', top: -14, left: `calc(${x * 100}% - 20px)`, width: 40, height: 40, borderRadius: 20, background: '#fff', boxShadow: '0 4px 14px rgba(0,0,0,.5)' }} />
      </div>
    </div>
  );
  return (
    <AbsoluteFill>
      <Words text="Hazla tuya." from={start} to={start + 175} y={150} />
      <Stage y={380} scale={1.7}><Phone track={track} /></Stage>
      <div style={{ position: 'absolute', left: 80, right: 80, top: lerp(1950, 1290, card), padding: '44px 48px', borderRadius: 48, background: 'rgba(22,22,28,.94)',
        boxShadow: '0 0 0 2px #ffffff1a, 0 40px 80px rgba(0,0,0,.6)', fontFamily: FONT, display: 'grid', gap: 34 }}>
        {slider('Ancho', v((l) => (l[0] - 120) / 90))}
        {slider('Alto', v((l) => (l[1] - 24) / 18))}
        {slider('Esquinas', v((l) => l[2] / 20))}
        <div style={{ display: 'flex', gap: 22, alignItems: 'center' }}>
          <span style={{ color: '#d6d6de', fontSize: 34, width: 190 }}>Color</span>
          {sw.map((c) => <div key={c} style={{ width: 58, height: 58, borderRadius: 29, background: c, boxShadow: `0 0 0 3px ${looks[k][3] === c ? '#fff' : '#ffffff30'}` }} />)}
        </div>
        <div style={{ color: '#9a9aa6', fontSize: 30 }}>6 animaciones · siempre visible · vibración · porcentajes</div>
      </div>
    </AbsoluteFill>
  );
};

const Volume: React.FC<{ start: number }> = ({ start }) => {
  const f = useCurrentFrame() - start;
  const { fps } = useVideoConfig();
  return (
    <AbsoluteFill>
      <Words text="Y un volumen" from={start} to={start + 172} y={130} />
      <Words text="a tu estilo." from={start + 8} to={start + 172} y={270} color="#b9b9c4" weight={500} />
      <div style={{ position: 'absolute', top: 470, left: 60, right: 60, display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', rowGap: 70,
        opacity: interpolate(f, [160, 172], [1, 0], clamp) }}>
        {STYLES.map((name, i) => {
          const a = spring({ frame: f - 14 - i * 5, fps, config: { damping: 13, stiffness: 120 } });
          const level = 0.3 + 0.55 * (0.5 + 0.5 * Math.sin((f + i * 11) / 12));
          return (
            <div key={name} style={{ display: 'grid', justifyItems: 'center', gap: 14, opacity: a, transform: `translateY(${lerp(60, 0, a)}px) scale(${lerp(0.8, 1, a)})` }}>
              <VolStyle i={i} level={level} />
              <div style={{ color: '#d6d6de', fontFamily: FONT, fontSize: 32, fontWeight: 500 }}>{name}</div>
            </div>
          );
        })}
      </div>
      <Words text="Toca la barra y el volumen va justo ahí." from={start + 70} to={start + 172} y={1580} size={50} weight={500} color="#9a9aa6" />
    </AbsoluteFill>
  );
};

const Numbers: React.FC<{ start: number }> = ({ start }) => {
  const f = useCurrentFrame() - start;
  const { fps } = useVideoConfig();
  const rows: [string, string, string][] = [['10', 'cosas en la isla', '#fff'], ['8', 'estilos de volumen', '#8b7cff'], ['6', 'animaciones', ORANGE], ['0', 'datos fuera de tu móvil', GREEN]];
  return (
    <AbsoluteFill style={{ opacity: interpolate(f, [86, 98], [1, 0], clamp) }}>
      <div style={{ position: 'absolute', top: 400, left: 40, right: 60, display: 'grid', gap: 60, fontFamily: FONT }}>
        {rows.map(([n, l, c], i) => {
          const a = spring({ frame: f - i * 12, fps, config: { damping: 12, stiffness: 140 } });
          return (
            <div key={l} style={{ display: 'flex', alignItems: 'center', gap: 40, opacity: a, transform: `translateX(${lerp(-80, 0, a)}px)` }}>
              <span style={{ fontSize: 220, fontWeight: 750, color: c, letterSpacing: '-0.05em', lineHeight: 0.9, width: 270, textAlign: 'right', fontVariantNumeric: 'tabular-nums' }}>{n}</span>
              <span style={{ fontSize: 58, fontWeight: 550, color: '#e6e6ee', lineHeight: 1.05, maxWidth: 560 }}>{l}</span>
            </div>
          );
        })}
      </div>
    </AbsoluteFill>
  );
};

const End: React.FC<{ start: number }> = ({ start }) => {
  const f = useCurrentFrame() - start;
  const { fps } = useVideoConfig();
  const s = spring({ frame: f, fps, config: { damping: 12, stiffness: 90 } });
  const btn = spring({ frame: f - 26, fps, config: { damping: 14 } });
  const pulse = 1 + 0.025 * Math.sin(Math.max(0, f - 50) / 6);
  return (
    <AbsoluteFill style={{ alignItems: 'center' }}>
      <div style={{ position: 'absolute', top: 480, width: 820, height: 820, borderRadius: 820, background: 'radial-gradient(circle,#7c6cff40,transparent 65%)', opacity: s }} />
      <svg width={280} height={280} viewBox="0 0 108 108" style={{ position: 'absolute', top: 620, transform: `scale(${0.7 + 0.3 * s})`, opacity: s }}>
        <rect x={6} y={6} width={96} height={96} rx={24} fill="#000" stroke="#ffffff26" strokeWidth={0.6} />
        <path d={M_PATH} fill="#fff" transform="translate(0,-1)" />
      </svg>
      <Words text="Martos" from={start + 8} to={start + 999} y={960} size={140} />
      <Words text="La isla para tu Android." from={start + 16} to={start + 999} y={1130} size={56} weight={500} color="#b9b9c4" />
      <div style={{ position: 'absolute', top: 1300, opacity: btn, transform: `scale(${lerp(0.9, 1, btn) * pulse})`, padding: '32px 70px', borderRadius: 99,
        background: '#fff', color: '#000', fontFamily: FONT, fontWeight: 650, fontSize: 46, boxShadow: '0 20px 60px -10px #7c6cff99' }}>Descárgala gratis</div>
      <div style={{ position: 'absolute', top: 1460, opacity: btn, color: '#8d8d98', fontFamily: FONT, fontSize: 34 }}>Android 12 o superior · enlace en la bio</div>
    </AbsoluteFill>
  );
};

export const DURATION = 1150;

export const Anuncio: React.FC = () => {
  const f = useCurrentFrame();
  const seg = (a: number, b: number) => f >= a && f < b;
  const glow = f < 440 ? '#5b4bd6' : f < 600 ? '#2f7a55' : f < 780 ? '#6a2b5a' : f < 960 ? '#2b4f8a' : '#5b4bd6';
  return (
    <AbsoluteFill style={{ background: '#000' }}>
      <div style={{ opacity: interpolate(f, [0, 30], [0, 1], clamp) }}><Backdrop glow={glow} /></div>
      {seg(0, 106) && <Intro />}
      {seg(96, 440) && <Showcase start={110} />}
      {seg(436, 600) && <TwoAtOnce start={440} />}
      {seg(596, 780) && <Customize start={600} />}
      {seg(776, 960) && <Volume start={785} />}
      {seg(955, 1060) && <Numbers start={960} />}
      {seg(1052, DURATION) && <End start={1054} />}
    </AbsoluteFill>
  );
};
