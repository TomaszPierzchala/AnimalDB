import Snowfall from './Snowfall.jsx';
import winterMouse from '../assets/winter-mouse.webp';

export default function RightSidebar() {
  return (
    <aside className="app-right-sidebar" aria-hidden="true">
      <Snowfall />
      <img className="winter-mouse" src={winterMouse} alt="" />
    </aside>
  );
}
