import { useState } from 'react';

import TwoColumnView from './views/TwoColumnView';

import GitHubLink from './components/GitHubLink';
import Sidebar from './components/Sidebar';
import RightSidebar from './components/RightSidebar';
import BuildInfo from './components/BuildInfo';
import TransgenicLineView from './views/TransgenicLineView';
import TransgenicLineGenesView from './views/TransgenicLineGenesView';
import MiceView from './views/MiceView';
import MatingView from "./views/MatingView";

import { FIRST, SECOND } from './utils/const';

import {
  VIEW_GENE,
  VIEW_STRAIN,
  VIEW_TRANSLINE,
  VIEW_TRANSLINEGENES,
  VIEW_MICE,
  VIEW_MATING,
  navigationItems
} from './viewNames';

import {
  createGene,
  deleteGene,
  getGenes,
  updateGene
} from './api/geneApi';
import {
  createStrain,
  deleteStrain,
  getStrains,
  updateStrain
} from './api/strainApi';

import './App.css';

function App() {
  const [activeView, setActiveView] = useState(() => {
    const savedView = localStorage.getItem('activeView');

    return navigationItems.some(
        item => item.id === savedView
    )
        ? savedView
        : VIEW_GENE;
  });

  function changeView(view) {
    setActiveView(view);
    localStorage.setItem('activeView', view);
  }

  function renderActiveView() {
    switch (activeView) {
      case VIEW_GENE:
        return renderGeneView();

      case VIEW_STRAIN:
        return renderStrainView();

      case VIEW_TRANSLINE:
        return renderTransgenicLineView();

      case VIEW_TRANSLINEGENES:
        return renderTransgenicLineGenesView();

      case VIEW_MICE:
        return renderMiceView();

      case VIEW_MATING:
        return renderMatingView()

      default:
        return renderGeneView();
    }
  }

  function renderGeneView() {
    return (
      <TwoColumnView
        entityName='Gene'
        firstName='symbol'
        secondName='description'
        warningKey={FIRST}
        createApi={createGene}
        getApi={getGenes}
        updateApi={updateGene}
        deleteApi={deleteGene}
      />
    );
  }

  function renderStrainView() {
    return (
      <TwoColumnView
        entityName='Strain'
        firstName='code'
        secondName='name'
        warningKey={FIRST | SECOND}
        createApi={createStrain}
        getApi={getStrains}
        updateApi={updateStrain}
        deleteApi={deleteStrain}
      />
    );
  }
 
  function renderTransgenicLineView() {
    return <TransgenicLineView />;
  }

  function renderTransgenicLineGenesView() {
	return <TransgenicLineGenesView/>;
  }

  function renderMiceView(){
    return <MiceView/>;
  }

  function renderMatingView(){
    return <MatingView/>;
  }

  return (
    <div className="app-layout">
      <aside className="app-sidebar">
        <div className="app-logo">
          AnimalDB
        </div>

        <Sidebar
          activeView={activeView}
          onViewChange={changeView}
        />
		
		<GitHubLink />
      </aside>

      <main className="app-content">
        {renderActiveView()}
        <BuildInfo />
      </main>

      <RightSidebar />
    </div>
  );
}

export default App;