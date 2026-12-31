import GitHubLink from './GitHubLink';
import NavigationSidebar from './NavigationSidebar.jsx';
import {leftNavigationItems} from '../viewNames'

export default function LeftSidebar(
    {
        activeView,
        onViewChange
    }) {
  return (
      <aside className="app-left-sidebar">
          <div className="sidebar-header app-logo">
              AnimalDB
          </div>

          <NavigationSidebar
              navigationItems={leftNavigationItems}
              activeView={activeView}
              onViewChange={onViewChange}
              ariaLabel={"Animal management"}
          />

          <GitHubLink />
      </aside>
  );
}
