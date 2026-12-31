import Snowfall from './Snowfall.jsx';
import winterMouse from '../assets/winter-mouse.webp';
import NavigationSidebar from "./NavigationSidebar.jsx";
import {rightNavigationItems} from "../viewNames.js";

export default function RightSidebar(
    {
        activeView,
        onViewChange
    }) {
  return (
    <aside className="app-right-sidebar">
        <div className="sidebar-header" aria-hidden="true" />
        <NavigationSidebar
            navigationItems={rightNavigationItems}
            activeView={activeView}
            onViewChange={onViewChange}
            ariaLabel={"Laboratory administration"}
        />
      <Snowfall />
      <img className="winter-mouse" src={winterMouse} alt="" />
    </aside>
  );
}
