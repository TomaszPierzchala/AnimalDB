import './NavigationSidebar.css';


function NavigationSidebar({
  navigationItems,
  activeView,
  onViewChange,
  ariaLabel
}) {
  return (
    <nav
      className="navigation-sidebar"
      aria-label={ariaLabel}
    >
      {navigationItems.map((item) => (
        <button
          key={item.id}
          type="button"
          className={
            activeView === item.id
              ? 'sidebar-link sidebar-link-active'
              : 'sidebar-link'
          }
          onClick={() => onViewChange(item.id)}
        >
          {item.label}
        </button>
      ))}
    </nav>
  );
}

export default NavigationSidebar;
