import { useState } from 'react';

import TwoColumnView from './views/TwoColumnView';
import WorkInProgressBar from "./views/WorkInProgress";

import LeftSidebar from './components/LeftSidebar';
import RightSidebar from './components/RightSidebar';
import BuildInfo from './components/BuildInfo';
import TransgenicLineView from './views/TransgenicLineView';
import TransgenicLineGenesView from './views/TransgenicLineGenesView';
import MiceView from './views/MiceView';
import MatingView from "./views/MatingView";

import { FIRST, SECOND, VAR_MAX_LENGTH } from './utils/const';

import {
  // Left sidebar
  VIEW_GENE,
  VIEW_STRAIN,
  VIEW_TRANSLINE,
  VIEW_TRANSLINEGENES,
  VIEW_MICE,
  VIEW_MATING,
  leftNavigationItems,
  // Right sidebar
  VIEW_PERSONS,
  rightNavigationItems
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
import {
    createPerson,
    deletePerson,
    getPersons,
    updatePerson
} from './api/personApi';

import './App.css';

function App() {
  const [activeView, setActiveView] = useState(() => {
    const savedView = localStorage.getItem('activeView');

      return [...leftNavigationItems, ...rightNavigationItems].some(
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

      case VIEW_PERSONS:
          return renderPersonsView()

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

  function renderPersonsView() {
      return (
          <>
              <TwoColumnView
                  entityName='Person'
                  firstName='name'
                  secondName='description'
                  warningKey={FIRST}
                  firstMaxLength={VAR_MAX_LENGTH}
                  createApi={createPerson}
                  getApi={getPersons}
                  updateApi={updatePerson}
                  deleteApi={deletePerson}
              />
              <WorkInProgressBar/>
          </>
      );
  }

  return (
    <div className="app-layout">
      <LeftSidebar
          activeView={activeView}
          onViewChange={changeView}
      />

      <main className="app-content">
        {renderActiveView()}
        <BuildInfo />
      </main>

      <RightSidebar
          activeView={activeView}
          onViewChange={changeView}
      />
    </div>
  );
}

export default App;