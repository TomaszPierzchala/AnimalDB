import './Snowfall.css';

const PETALS = 25;
const snowflakes = Array.from({ length: PETALS }, (_, i) => ({
  left: `${12 + (i * 37) % 76}%`,
  fontSize: `${10 + (i * 7) % 13}px`,
  '--fall-duration': `${10 + i % 7}s`,
  '--sway-duration': `${2 + (i % 5) * 0.4}s`,
  '--delay': `${-i * 0.85}s`
}));

export default function Snowfall() {
  return (
    <div className="snowfall">
      {snowflakes.map((style, i) => (
        <span key={i} className="snowflake" style={style}>
          <span>{i % 3 === 0 ? '•' : '❄︎'}</span>
        </span>
      ))}
    </div>
  );
}
