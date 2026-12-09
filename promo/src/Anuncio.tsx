import React from 'react';
import { AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig, Easing } from 'remotion';

/* Anuncio de Martos: negro, puntos flotando, frases grandes y la isla de verdad moviéndose. */

const FONT = '"Inter Display", Inter, system-ui, sans-serif';
const DP = 1.46; // px de vídeo por dp del móvil
const M_PATH =
  'M31,75V35.5a2.5,2.5 0,0 1,4.3,-1.8L54,54.5l18.7,-20.8a2.5,2.5 0,0 1,4.3,1.8V75a2,2 0,0 1,-2,2h-8a2,2 0,0 1,-2,-2V56.2l-9.3,10.6a2.3,2.3 0,0 1,-3.4,0L43,56.2V75a2,2 0,0 1,-2,2h-8a2,2 0,0 1,-2,-2z';

const clamp = { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' } as const;
const lerp = (a: number, b: number, t: number) => a + (b - a) * t;
const mixHex = (a: string, b: string, t: number) => {
  const p = (h: string) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16));
  const [x, y] = [p(a), p(b)];
  return `rgb(${x.map((v, i) => Math.round(lerp(v, y[i], t))).join(',')})`;
};

/* ---------- puntos flotando ---------- */
const DOTS = Array.from({ length: 90 }, (_, i) => {
  let s = (i + 1) * 9301 + 49297;
  const r = () => ((s = (s * 16807) % 2147483647) / 2147483647);
  return { x: r() * 1080, y: r() * 1920, z: 0.3 + r() * 0.7, ph: r() * Math.PI * 2, sp: 0.2 + r() * 0.6 };
});
const Dots: React.FC<{ opacity?: number }> = ({ opacity = 1 }) => {
  const f = useCurrentFrame();
  return (
    <AbsoluteFill style={{ opacity }}>
      <svg width={1080} height={1920}>
        {DOTS.map((d, i) => {
          const y = (((d.y - f * d.sp * d.z * 1.6) % 1920) + 1920) % 1920;
          const x = d.x + Math.sin(f / 50 + d.ph) * 14 * d.z;
          const tw = 0.35 + 0.65 * (0.5 + 0.5 * Math.sin(f / 22 + d.ph));
          return <circle key={i} cx={x} cy={y} r={1.2 + d.z * 2.4} fill="#fff" opacity={0.12 + 0.5 * d.z * tw} />;
        })}
      </svg>
    </AbsoluteFill>
  );
};

/* ---------- textos ---------- */
const Line: React.FC<{ text: string; from: number; to: number; y: number; size?: number; weight?: number; color?: string }> = ({
  text, from, to, y, size = 128, weight = 600, color = '#fff',
}) => {
  const f = useCurrentFrame();
  const a = interpolate(f, [from, from + 14, to - 12, to], [0, 1, 1, 0], clamp);
  const blur = interpolate(f, [from, from + 14], [18, 0], clamp);
  const dy = interpolate(f, [from, from + 20], [40, 0], { ...clamp, easing: Easing.out(Easing.cubic) });
  return (
    <div style={{ position: 'absolute', top: y, width: '100%', textAlign: 'center', opacity: a, filter: `blur(${blur}px)`,
      transform: `translateY(${dy}px)`, fontFamily: FONT, fontWeight: weight, fontSize: size, letterSpacing: '-0.035em', color, lineHeight: 1.04 }}>
      {text}
    </div>
  );
};

/* ---------- la isla ---------- */
type Kind = 'idle' | 'music' | 'musicOpen' | 'timer' | 'rec' | 'msg' | 'hidden';
type St = { at: number; w: number; h: number; r: number; color: string; kind: Kind };

const islandAt = (f: number, fps: number, track: St[]) => {
  let i = 0;
  while (i + 1 < track.length && track[i + 1].at <= f) i++;
  const cur = track[i], prev = track[Math.max(0, i - 1)];
  const t = i === 0 ? 1 : spring({ frame: f - cur.at, fps, config: { damping: 13, stiffness: 140, mass: 0.9 } });
  const fade = i === 0 ? 1 : interpolate(f - cur.at, [3, 12], [0, 1], clamp);
  return {
    w: lerp(prev.w, cur.w, t), h: lerp(prev.h, cur.h, t), r: Math.max(0, lerp(prev.r, cur.r, t)),
    color: mixHex(prev.color, cur.color, Math.min(1, t)), kind: cur.kind, fade,
  };
};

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
  <div style={{ width: s, height: s, borderRadius: r, background: 'linear-gradient(135deg,#ff8a5c,#7c6cff 70%)', flex: 'none' }} />
);
const clock = (sec: number) => `${String(Math.floor(sec / 60)).padStart(2, '0')}:${String(Math.floor(sec % 60)).padStart(2, '0')}`;

const IslandContent: React.FC<{ kind: Kind; w: number; h: number; fade: number }> = ({ kind, w, h, fade }) => {
  const f = useCurrentFrame();
  const side = { width: (w - 30 * DP) / 2, display: 'flex', alignItems: 'center' } as const;
  const txt = { fontFamily: FONT, fontWeight: 600, fontSize: 18 * DP * 0.9, fontVariantNumeric: 'tabular-nums' } as const;
  let inner: React.ReactNode = null;
  if (kind === 'music') inner = <><div style={side}><Art s={h - 16} r={8} /></div><div style={{ ...side, justifyContent: 'flex-end' }}><Eq /></div></>;
  if (kind === 'timer') inner = <><div style={{ ...side, color: '#ffb366', ...txt }}>◷</div><div style={{ ...side, justifyContent: 'flex-end', color: '#ffb366', ...txt }}>{clock(83 + f / 30)}</div></>;
  if (kind === 'rec') inner = <><div style={side}><div style={{ width: 16, height: 16, borderRadius: 8, background: '#ff5a5f', opacity: 0.5 + 0.5 * Math.sin(f / 5) }} /></div><div style={{ ...side, justifyContent: 'flex-end', color: '#ff5a5f', ...txt }}>{clock(12 + f / 30)}</div></>;
  if (kind === 'msg') inner = <><div style={side}><div style={{ width: h - 14, height: h - 14, borderRadius: 99, background: '#25d366' }} /></div><div style={{ ...side, justifyContent: 'flex-end', color: '#fff', ...txt }}>Lucía</div></>;
  if (kind === 'musicOpen') {
    const btn = (size: number, bg: string, d: React.ReactNode) => (
      <div style={{ width: size, height: size, borderRadius: size, background: bg, display: 'grid', placeItems: 'center' }}>{d}</div>
    );
    return (
      <div style={{ position: 'absolute', inset: 0, padding: `${44 * DP}px ${22 * DP}px 0`, opacity: fade, display: 'flex', flexDirection: 'column', gap: 18 * DP }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 16 * DP }}>
          <Art s={60 * DP} r={16 * DP} />
          <div style={{ flex: 1, fontFamily: FONT }}>
            <div style={{ color: '#fff', fontSize: 17 * DP, fontWeight: 600 }}>Noches de verano</div>
            <div style={{ color: '#9a9aa2', fontSize: 14 * DP }}>Varios artistas</div>
          </div>
          <Eq scale={1.3} />
        </div>
        <div style={{ height: 5 * DP, borderRadius: 9, background: '#ffffff30' }}>
          <div style={{ height: '100%', width: `${32 + f / 12}%`, borderRadius: 9, background: '#fff' }} />
        </div>
        <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', gap: 24 * DP }}>
          {btn(48 * DP, '#ffffff24', <svg width={24 * DP} height={24 * DP} viewBox="0 0 24 24"><path fill="#fff" d="M21.5 7.3v9.4a1.3 1.3 0 0 1-2 1.1l-6.9-4.7a1.3 1.3 0 0 1 0-2.2l6.9-4.7a1.3 1.3 0 0 1 2 1.1zM12.2 7.3v9.4a1.3 1.3 0 0 1-2 1.1l-6.9-4.7a1.3 1.3 0 0 1 0-2.2l6.9-4.7a1.3 1.3 0 0 1 2 1.1z" /></svg>)}
          {btn(58 * DP, '#fff', <svg width={29 * DP} height={29 * DP} viewBox="0 0 24 24"><path fill="#000" d="M6.8 4h2.9a1.8 1.8 0 0 1 1.8 1.8v12.4a1.8 1.8 0 0 1-1.8 1.8H6.8A1.8 1.8 0 0 1 5 18.2V5.8A1.8 1.8 0 0 1 6.8 4zM14.3 4h2.9A1.8 1.8 0 0 1 19 5.8v12.4a1.8 1.8 0 0 1-1.8 1.8h-2.9a1.8 1.8 0 0 1-1.8-1.8V5.8A1.8 1.8 0 0 1 14.3 4z" /></svg>)}
          {btn(48 * DP, '#ffffff24', <svg width={24 * DP} height={24 * DP} viewBox="0 0 24 24"><path fill="#fff" d="M2.5 7.3v9.4a1.3 1.3 0 0 0 2 1.1l6.9-4.7a1.3 1.3 0 0 0 0-2.2L4.5 6.2a1.3 1.3 0 0 0-2 1.1zM11.8 7.3v9.4a1.3 1.3 0 0 0 2 1.1l6.9-4.7a1.3 1.3 0 0 0 0-2.2l-6.9-4.7a1.3 1.3 0 0 0-2 1.1z" /></svg>)}
        </div>
      </div>
    );
  }
  return <div style={{ position: 'absolute', inset: 0, display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '0 14px', opacity: fade }}>{inner}</div>;
};

/* ---------- el móvil ---------- */
const PW = 620, PH = 1300;
const Phone: React.FC<{ track: St[]; children?: React.ReactNode }> = ({ track, children }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const isl = islandAt(f, fps, track);
  const camY = 34;
  return (
    <div style={{ position: 'relative', width: PW, height: PH, borderRadius: 92, background: 'linear-gradient(150deg,#2a2c31,#111214)', padding: 14,
      boxShadow: '0 60px 120px -40px rgba(120,110,255,.35), inset 0 0 0 2px #3a3d44' }}>
      <div style={{ position: 'relative', width: '100%', height: '100%', borderRadius: 80, overflow: 'hidden',
        background: 'radial-gradient(120% 60% at 20% 8%,#33405e 0,transparent 60%),radial-gradient(90% 60% at 90% 85%,#5e3350 0,transparent 60%),linear-gradient(160deg,#151a28,#1d1522)' }}>
        <div style={{ position: 'absolute', top: 250, width: '100%', textAlign: 'center', color: '#fff', fontFamily: FONT, fontWeight: 600, fontSize: 150, letterSpacing: '-0.04em' }}>12:30</div>
        {isl.kind !== 'hidden' && (
          <div style={{ position: 'absolute', left: '50%', top: camY - (isl.kind === 'musicOpen' ? 15 * DP : isl.h / 2), transform: 'translateX(-50%)',
            width: isl.w, height: isl.h, borderRadius: isl.r, background: isl.color, overflow: 'hidden' }}>
            <IslandContent kind={isl.kind} w={isl.w} h={isl.h} fade={isl.fade} />
          </div>
        )}
        <div style={{ position: 'absolute', left: '50%', top: camY - 13, width: 26, height: 26, marginLeft: -13, borderRadius: 13, background: 'radial-gradient(circle at 40% 40%,#2b3446,#04050a 62%)' }} />
        {children}
      </div>
    </div>
  );
};

const idle = (at: number, extra: Partial<St> = {}): St => ({ at, w: 84 * DP, h: 30 * DP, r: 15 * DP, color: '#000000', kind: 'idle', ...extra });
const compact = (at: number, kind: Kind): St => ({ at, w: 148 * DP, h: 30 * DP, r: 15 * DP, color: '#000000', kind });

/* ---------- barra de volumen ---------- */
const VOL_STYLES = ['Píldora', 'Línea', 'Anillo', 'Segmentos', 'Neón', 'Tarjeta'];
const VolumeBar: React.FC<{ style: string; level: number; color: string; enter: number }> = ({ style, level, color, enter }) => {
  const x = lerp(160, 0, enter);
  const wrap = { position: 'absolute', right: 26, top: '50%', transform: `translate(${x}px,-50%)`, opacity: enter } as const;
  const L = 330;
  if (style === 'Anillo') {
    const r = 70, c = 2 * Math.PI * r * 0.75;
    return (
      <div style={{ ...wrap, width: 180, height: 180, borderRadius: 90, background: '#000', display: 'grid', placeItems: 'center' }}>
        <svg width={160} height={160} style={{ position: 'absolute', transform: 'rotate(135deg)' }}>
          <circle cx={80} cy={80} r={r} fill="none" stroke="#ffffff26" strokeWidth={14} strokeLinecap="round" strokeDasharray={`${c} 999`} />
          <circle cx={80} cy={80} r={r} fill="none" stroke={color} strokeWidth={14} strokeLinecap="round" strokeDasharray={`${c * level} 999`} />
        </svg>
        <div style={{ color: '#fff', fontFamily: FONT, fontWeight: 700, fontSize: 40 }}>{Math.round(level * 100)}</div>
      </div>
    );
  }
  if (style === 'Segmentos') {
    const n = 15, lit = Math.floor(level * n);
    return (
      <div style={{ ...wrap, background: '#000', borderRadius: 26, padding: 16, display: 'flex', flexDirection: 'column-reverse', gap: 6, height: L }}>
        {Array.from({ length: n }, (_, i) => <div key={i} style={{ flex: 1, width: 34, borderRadius: 9, background: i < lit ? color : '#ffffff22' }} />)}
      </div>
    );
  }
  if (style === 'Línea' || style === 'Neón') {
    const neon = style === 'Neón';
    return (
      <div style={{ ...wrap, width: 16, height: L, borderRadius: 16, background: neon ? color + '30' : '#000' }}>
        <div style={{ position: 'absolute', bottom: 0, width: '100%', height: `${level * 100}%`, borderRadius: 16, background: color, boxShadow: neon ? `0 0 18px ${color},0 0 48px ${color}` : 'none' }} />
      </div>
    );
  }
  if (style === 'Tarjeta') {
    return (
      <div style={{ ...wrap, background: '#000', borderRadius: 34, padding: '22px 22px', display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 16 }}>
        <div style={{ width: 16, height: L - 110, borderRadius: 16, background: '#ffffff22', position: 'relative', overflow: 'hidden' }}>
          <div style={{ position: 'absolute', bottom: 0, width: '100%', height: `${level * 100}%`, background: color }} />
        </div>
        <div style={{ color: '#fff', fontFamily: FONT, fontWeight: 600, fontSize: 26 }}>{Math.round(level * 100)}%</div>
      </div>
    );
  }
  return (
    <div style={{ ...wrap, width: 64, height: L, borderRadius: 32, background: '#000', overflow: 'hidden' }}>
      <div style={{ position: 'absolute', bottom: 0, width: '100%', height: `${level * 100}%`, background: color }} />
    </div>
  );
};

/* ---------- escenas ---------- */
const Intro: React.FC = () => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const s = spring({ frame: f - 8, fps, config: { damping: 11, stiffness: 90 } });
  const glow = interpolate(f, [8, 60], [0, 1], clamp);
  const out = interpolate(f, [100, 120], [1, 0], clamp);
  return (
    <AbsoluteFill style={{ alignItems: 'center', justifyContent: 'center', opacity: out }}>
      <div style={{ position: 'absolute', width: 700, height: 700, borderRadius: 700, background: 'radial-gradient(circle,#7c6cff55,transparent 65%)', opacity: glow }} />
      <svg width={340} height={340} viewBox="0 0 108 108" style={{ transform: `scale(${0.6 + 0.4 * s})`, opacity: s }}>
        <rect x={6} y={6} width={96} height={96} rx={24} fill="#000" stroke="#ffffff22" strokeWidth={0.6} />
        <path d={M_PATH} fill="#fff" transform="translate(0,-1)" />
      </svg>
      <Line text="Martos" from={34} to={120} y={1240} size={110} />
    </AbsoluteFill>
  );
};

const Showcase: React.FC<{ start: number }> = ({ start }) => {
  const f = useCurrentFrame() - start;
  const { fps } = useVideoConfig();
  const rise = spring({ frame: f, fps, config: { damping: 16, stiffness: 70 } });
  const track: St[] = [
    idle(start), compact(start + 40, 'music'),
    { at: start + 85, w: 382 * DP, h: 210 * DP, r: 38 * DP, color: '#000000', kind: 'musicOpen' },
    compact(start + 150, 'music'), compact(start + 185, 'timer'), compact(start + 230, 'rec'), compact(start + 275, 'msg'),
    idle(start + 320),
  ];
  const caps: [string, number, number][] = [['Música.', 62, 150], ['Cronómetro.', 185, 230], ['Grabadora.', 230, 275], ['Mensajes.', 275, 330]];
  return (
    <AbsoluteFill>
      <Line text="Tu Pixel." from={start - 10} to={start + 60} y={150} />
      <Line text="Ahora con isla." from={start + 14} to={start + 60} y={300} size={96} weight={500} color="#b9b9c4" />
      {caps.map(([t, a, b]) => <Line key={t} text={t} from={start + a} to={start + b} y={170} size={120} />)}
      <div style={{ position: 'absolute', left: (1080 - PW) / 2, top: lerp(1950, 440, rise), transform: 'scale(1.45)', transformOrigin: '50% 0' }}>
        <Phone track={track} />
      </div>
    </AbsoluteFill>
  );
};

const Customize: React.FC<{ start: number }> = ({ start }) => {
  const f = useCurrentFrame() - start;
  const { fps } = useVideoConfig();
  const looks: [number, number, number, string][] = [
    [148, 30, 15, '#000000'], [190, 36, 18, '#221a4a'], [120, 26, 4, '#0c2b3e'], [168, 40, 20, '#3a1222'],
    [140, 30, 9, '#0f2a1d'], [176, 34, 17, '#2e1438'], [148, 30, 15, '#000000'],
  ];
  const track: St[] = looks.map(([w, h, r, c], i) => ({ at: start + i * 22, w: w * DP, h: h * DP, r: r * DP, color: c, kind: 'music' as Kind }));
  const chips = ['6 animaciones', '12 colores', 'Tamaño', 'Esquinas', 'Siempre visible', 'Porcentajes', 'Brillo', 'Vibración'];
  const zoom = spring({ frame: f, fps, config: { damping: 18, stiffness: 60 } });
  return (
    <AbsoluteFill>
      <Line text="Hazla tuya." from={start} to={start + 175} y={150} />
      <div style={{ position: 'absolute', left: (1080 - PW) / 2, top: 460, transform: `scale(${lerp(1.45, 1.6, zoom)})`, transformOrigin: '50% 0' }}>
        <Phone track={track} />
      </div>
      <div style={{ position: 'absolute', top: 1330, width: '100%', display: 'flex', flexWrap: 'wrap', justifyContent: 'center', gap: 18, padding: '0 90px' }}>
        {chips.map((c, i) => {
          const a = spring({ frame: f - 40 - i * 6, fps, config: { damping: 14 } });
          return (
            <div key={c} style={{ opacity: a * interpolate(f, [160, 175], [1, 0], clamp), transform: `translateY(${lerp(30, 0, a)}px)`,
              padding: '18px 30px', borderRadius: 99, background: 'rgba(255,255,255,.08)', border: '1.5px solid rgba(255,255,255,.16)',
              color: '#fff', fontFamily: FONT, fontWeight: 500, fontSize: 36 }}>{c}</div>
          );
        })}
      </div>
    </AbsoluteFill>
  );
};

const Volume: React.FC<{ start: number }> = ({ start }) => {
  const f = useCurrentFrame() - start;
  const { fps } = useVideoConfig();
  const enter = spring({ frame: f - 20, fps, config: { damping: 14, stiffness: 120 } });
  const idx = Math.min(VOL_STYLES.length - 1, Math.max(0, Math.floor((f - 20) / 20)));
  const colors = ['#ffffff', '#8b7cff', '#4da3ff', '#3ddc84', '#ff5c8a', '#22d3ee'];
  const level = 0.35 + 0.4 * (0.5 + 0.5 * Math.sin(f / 9));
  return (
    <AbsoluteFill>
      <Line text="Y un volumen" from={start} to={start + 150} y={130} />
      <Line text="a tu estilo." from={start + 8} to={start + 150} y={270} color="#b9b9c4" weight={500} />
      <div style={{ position: 'absolute', left: (1080 - PW) / 2, top: 460 }}>
        <Phone track={[idle(start)]}>
          <VolumeBar style={VOL_STYLES[idx]} level={level} color={colors[idx]} enter={enter} />
        </Phone>
      </div>
      <div style={{ position: 'absolute', top: 1800, width: '100%', textAlign: 'center', color: '#8d8d98', fontFamily: FONT, fontSize: 40, opacity: enter }}>
        {VOL_STYLES[idx]} · 8 estilos
      </div>
    </AbsoluteFill>
  );
};

const End: React.FC<{ start: number }> = ({ start }) => {
  const f = useCurrentFrame() - start;
  const { fps } = useVideoConfig();
  const s = spring({ frame: f, fps, config: { damping: 12, stiffness: 90 } });
  const btn = spring({ frame: f - 30, fps, config: { damping: 14 } });
  return (
    <AbsoluteFill style={{ alignItems: 'center' }}>
      <div style={{ position: 'absolute', top: 520, width: 760, height: 760, borderRadius: 760, background: 'radial-gradient(circle,#7c6cff44,transparent 65%)', opacity: s }} />
      <svg width={260} height={260} viewBox="0 0 108 108" style={{ position: 'absolute', top: 640, transform: `scale(${0.7 + 0.3 * s})`, opacity: s }}>
        <rect x={6} y={6} width={96} height={96} rx={24} fill="#000" stroke="#ffffff22" strokeWidth={0.6} />
        <path d={M_PATH} fill="#fff" transform="translate(0,-1)" />
      </svg>
      <Line text="Martos" from={start + 10} to={start + 999} y={960} size={130} />
      <Line text="La isla para tu Pixel." from={start + 20} to={start + 999} y={1120} size={54} weight={500} color="#b9b9c4" />
      <div style={{ position: 'absolute', top: 1300, opacity: btn, transform: `scale(${lerp(0.9, 1, btn)})`, padding: '30px 64px', borderRadius: 99,
        background: '#fff', color: '#000', fontFamily: FONT, fontWeight: 600, fontSize: 44 }}>Descárgala gratis</div>
      <div style={{ position: 'absolute', top: 1450, opacity: btn, color: '#8d8d98', fontFamily: FONT, fontSize: 32 }}>Android 12 o superior</div>
    </AbsoluteFill>
  );
};

export const Anuncio: React.FC = () => {
  const f = useCurrentFrame();
  const seg = (a: number, b: number) => f >= a && f < b;
  return (
    <AbsoluteFill style={{ background: '#000' }}>
      <Dots opacity={interpolate(f, [0, 30], [0, 1], clamp)} />
      {seg(0, 125) && <Intro />}
      {seg(110, 470) && <Showcase start={130} />}
      {seg(460, 650) && <Customize start={470} />}
      {seg(640, 790) && <Volume start={650} />}
      {seg(780, 900) && <End start={790} />}
    </AbsoluteFill>
  );
};
