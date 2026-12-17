import {useEffect, useMemo, useRef, useState} from 'react';

import AddNewRecordRow from './AddNewRecordRow';
import EditRecordActionsRow from './EditRecordActionsRow.jsx';
import WorkInProgressBar from "./WorkInProgress";
import ErrorBanner from '../components/ErrorBanner';
import MouseAnimalNumberInput from "../components/MouseAnimalNumberInput.jsx";
import useFadingError from "../hooks/fadingError";
import {useEditKeyDown} from '../hooks/useEditKeyDown'

import {doesExistActiveMatingByMouseId} from '../api/matingApi.js'
import {createMouse, deleteMouse, getMice, getNextAnimalNumber, updateMouse} from '../api/miceApi';
import {getTransLinesGroupedByStrainId} from "../api/transgenicLineApi.js";

import {todayAsInputDate} from '../utils/timeUtils'
import {conditionalClearStorage} from '../utils/devUtils';
import './View.css';



const COLUMNS = [
    { name: 'animalNumber', label: 'Animal number' },
    { name: 'sex', label: 'Sex' },
    { name: 'strainTransgenicLineId', label: 'Strain/Transgenic line' },
    { name: 'labProcedureId', label: 'Lab procedure' },
    { name: 'motherAnimalNumber', label: '♀ Mother Animal Number' },
    { name: 'fatherAnimalNumber', label: '♂ Father Animal Number' },
    { name: 'birthDate', label: 'Birth date' },
    { name: 'deathDate', label: 'Death date' },
    { name: 'room', label: 'Room' },
    { name: 'rack', label: 'Rack' },
    { name: 'cage', label: 'Cage' },
    { name: 'origin', label: 'Origin' },
    { name: 'note', label: 'Note' }
];
const REQUIRED_COLUMNS = [
    'animalNumber',
    'sex',
    'strainTransgenicLineId',
    'motherAnimalNumber',
    'fatherAnimalNumber'
];
const EDITABLE_MOUSE_FIELDS = [
    'animalNumber',
    'sex',
    'transgenicLineId',
    'labProcedureId',
    'motherAnimalNumber',
    'fatherAnimalNumber',
    'birthDate',
    'deathDate',
    'room',
    'rack',
    'cage',
    'origin',
    'note'
];
const PAGE_SIZE = 20;

function createEmptyMouse(animalNumber) {
    return {
        id: null,
        animalNumber,
        sex: 'M',
        strainId: null,
        transgenicLineId: null,
        labProcedureId: null,
        motherAnimalNumber: null,
        fatherAnimalNumber: null,
        birthDate: '',
        deathDate: '',
        room: '',
        rack: '',
        cage: '',
        origin: '',
        note: ''
    };
}

function toMouseRequest(mouse) {
    return {
        animalNumber: mouse.animalNumber,
        sex: mouse.sex,
        strainId: mouse.strainId,
        strainTransgenicLineId: mouse.transgenicLineId,
        labProcedureId: mouse.labProcedureId,
        motherAnimalNumber: mouse.motherAnimalNumber,
        fatherAnimalNumber: mouse.fatherAnimalNumber,
        birthDate: mouse.birthDate,
        deathDate: mouse.deathDate,
        room: mouse.room,
        rack: mouse.rack,
        cage: mouse.cage,
        origin: mouse.origin,
        note: mouse.note
    };
}

function NoteCell({value}) {
    const noteRef = useRef(null);

    const displayedValue = value
        .split('\n')
        .filter(line => line.trim() !== '')
        .join('\n');

    useEffect(() => {
        if (noteRef.current) {
            noteRef.current.scrollTop =
                noteRef.current.scrollHeight;
        }
    }, [displayedValue]);

    return (
        <div ref={noteRef} className="mice-note-scroll">
            {displayedValue}
        </div>
    );
}

function MiceView() {

    // =========================
    // STATE
    // =========================

    const [mice, setMice] = useState([]);
    const [editedMouse, setEditedMouse] = useState(null);
    const [strainTransgenicLinesByStrainId, setStrainTrLinesByStrainId] = useState({});
    const strainTransgenicLines = useMemo(
        () => {
            console.log("useMemo: Flattening transgenic lines");
            return Object.values(strainTransgenicLinesByStrainId).flat()
        },
        [strainTransgenicLinesByStrainId]
    );
    const [activeMatingStatus, setActiveMatingStatus] = useState(null);

    const STORAGE_KEY = 'miceSelectedColumns';
    const CLEAR_STORAGE = false

    const [selectedColumns, setSelectedColumns] =
        useState(() => {

            conditionalClearStorage(STORAGE_KEY, CLEAR_STORAGE);

            const savedColumns =
                localStorage.getItem(STORAGE_KEY);

            if (!savedColumns) {
                return REQUIRED_COLUMNS;
            }

            try {
                const parsed = JSON.parse(savedColumns);

                if (!Array.isArray(parsed)) {
                    return REQUIRED_COLUMNS;
                }

                const validColumnNames =
                    COLUMNS.map(column => column.name);

                const validParsed = parsed.filter(name =>
                    validColumnNames.includes(name)
                );
                const validParsedAndRequired = [...validParsed, ...REQUIRED_COLUMNS];

                return [...new Set(validParsedAndRequired)]; // UNIQUE

            } catch (err) {
                console.error(
                    `Could not read saved 'miceSelectedColumns':`,
                    err.message
                );
                return REQUIRED_COLUMNS;
            }
        });

    const [page, setPage] = useState(0);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);

    const [sortBy, setSortBy] =
        useState('animalNumber');

    const [direction, setDirection] =
        useState('asc');

    const {
        error,
        errorFading,
        showError
    } = useFadingError();


    // =========================
    // DERIVED VALUES
    // =========================

    const isAddingMouse = editedMouse?.id === null;
    const isEditingMouse = editedMouse?.id != null;
    const isAnimalNumberValid =
        Number.isSafeInteger(editedMouse?.animalNumber) &&
        editedMouse.animalNumber > 0;

    const visibleColumns =
        COLUMNS.filter(column =>
            selectedColumns.includes(column.name)
        );

    const originalEditedMouse =
        mice.find(mouse => mouse.id === editedMouse?.id);

    const editedMouseChanged =
        originalEditedMouse !== undefined &&
        EDITABLE_MOUSE_FIELDS.some(
            fieldName =>
                editedMouse[fieldName] !==
                originalEditedMouse[fieldName]
        );

    useEditKeyDown({
        isEditing: isEditingMouse,
        hasChanges: editedMouseChanged,
        isAdding: isAddingMouse,
        onSave: saveEditedMouse,
        onAccept: acceptNewMouse,
        onCancel: clearEditedMouse
    });

    // =========================
    // EFFECTS
    // =========================
    const editedMouseId = editedMouse?.id;

    useEffect(() => {
        let cancelled = false;

        setActiveMatingStatus(null);

        if (editedMouseId == null) return;

        async function loadActiveMatingStatus() {
            try {
                const exists =
                    await doesExistActiveMatingByMouseId(editedMouseId);

                if (!cancelled) {
                    setActiveMatingStatus({
                        mouseId: editedMouseId,
                        exists
                    });
                }
            } catch (err) {
                if (!cancelled) {
                    showError(
                        `Could not check active mating.\n${err.message}`
                    );
                }
            }
        }

        loadActiveMatingStatus();

        return () => {
            cancelled = true;
        };
    }, [editedMouseId]);

    useEffect(() => {
        async function loadStrainTransgenicLines() {
            try{
                const strainData = await getTransLinesGroupedByStrainId();
                setStrainTrLinesByStrainId(
                    strainData !== null &&
                    typeof strainData === 'object' &&
                    !Array.isArray(strainData)
                        ? strainData
                        : {}
                );
            } catch (err) {
                showError(
                    `Could not load initial strainTransgenicLines.\n${err.message}`
                );
            }
        }

        loadStrainTransgenicLines();
    }, []);

    useEffect(() => {
        loadMice();
    }, [page, sortBy, direction]);

    useEffect(() => {
        localStorage.setItem(
            STORAGE_KEY,
            JSON.stringify(selectedColumns)
        );
    }, [selectedColumns]);


    // =========================
    // DATA LOADING
    // =========================

    async function loadMice() {
        try {
            const data = await getMice({
                page,
                size: PAGE_SIZE,
                sortBy,
                direction
            });

            setMice(data.content ?? []);
            setTotalPages(data.page.totalPages ?? 0);
            setTotalElements(data.page.totalElements ?? 0);

        } catch (err) {
            showError(
                `Could not load mice.\n${err.message}`
            );
        }
    }


    // =========================
    // ADDING
    // =========================


    async function startAddingMouse() {
        if (strainTransgenicLines.length === 0) {
            showError('No strain/transgenic lines available.');
            return;
        }

        try {
            const nextAnimalNumber = await getNextAnimalNumber();
            const newMouse = createEmptyMouse(nextAnimalNumber);
            const line = strainTransgenicLines[0];

            newMouse.transgenicLineId = line.id;
            newMouse.strainId = line.strainId;

            setEditedMouse(newMouse);

        } catch (err) {
            showError(
                `Could not start adding mouse.\n${err.message}`
            );
        }
    }

    async function acceptNewMouse() {
        if(notValidAnimalNumberError()) return

        try {
            await createMouse(
                toMouseRequest(editedMouse));

            clearEditedMouse();
            await loadMice();

        } catch (err) {
            showError(
                `Could not create mouse.\n${err.message}`
            );
        }
    }

    // =========================
    // EDITING
    // =========================

    function startEditingMouse(mouse) {
        if (editedMouse?.id === mouse.id) return;

        setEditedMouse({ ...mouse });
    }

    function changeEditedMouseField(fieldName, value) {
        setEditedMouse(current => ({
            ...current,
            [fieldName]: value
        }));
    }

    function changeEditedMouseTransgenicLine(transgenicLineId) {
        const line = strainTransgenicLines.find(
            line => line.id === transgenicLineId
        );

        if (!line) {
            showError(`Transgenic line with ID ${transgenicLineId} not found.`);
            return;
        }

        setEditedMouse(current => ({
            ...current,
            transgenicLineId: line.id,
            strainId: line.strainId
        }));
    }

    function clearEditedMouse() {
        setEditedMouse(null);
    }

    async function saveEditedMouse() {
        if(notValidAnimalNumberError()) return

        try {
            await updateMouse(
                editedMouse.id,
                toMouseRequest(editedMouse)
            );

            clearEditedMouse();

            await loadMice();

        } catch (err) {
            showError(
                `Could not update mouse.\n${err.message}`
            );
        }
    }

    async function deleteEditedMouse() {
        try {
            await deleteMouse(editedMouse.id);

            clearEditedMouse();

            await loadMice();

        } catch (err) {
            showError(
                `Could not delete mouse.\n${err.message}`
            );
        }
    }
    // =========================
    // ERROR HELPER
    // =========================
    function notValidAnimalNumberError(){
        if (!isAnimalNumberValid) {
            showError('Animal number must be a positive integer.');
            return true
        }
        return false
    }

    // =========================
    // COLUMNS / SORTING
    // =========================

    function toggleColumn(columnName) {
        setSelectedColumns(currentColumns => {

            if (currentColumns.includes(columnName)) {
                return currentColumns.filter(
                    name => name !== columnName
                );
            }

            return [
                ...currentColumns,
                columnName
            ];
        });
    }

    function handleSort(columnName) {

        if (sortBy === columnName) {
            setDirection(
                current =>
                    current === 'asc'
                        ? 'desc'
                        : 'asc'
            );
        } else {
            setSortBy(columnName);
            setDirection('asc');
        }

        setPage(0);
    }

    function sortIndicator(columnName) {

        if (sortBy !== columnName) {
            return '';
        }

        return direction === 'asc'
            ? ' ▲'
            : ' ▼';
    }


    // =========================
    // RENDER HELPERS
    // =========================

    function displayValue(mouse, columnName) {
        if (columnName === 'strainTransgenicLineId') {
            return `${mouse.transgenicLineStrainCode} — ${mouse.transgenicLineStrainName} : ${mouse.transgenicLineName ?? "—"}`;
        }
        if (columnName === 'sex') {
            if (mouse.sex === 'M') {
                return '♂ M';
            }

            if (mouse.sex === 'F') {
                return '♀ F';
            }

            return '—';
        }

        const value = mouse[columnName];

        return value ?? '—';
    }

    function renderEditableCell(column) {
        if (column.name === 'motherAnimalNumber') {
            return (
                <MouseAnimalNumberInput
                    editedMouse={editedMouse}
                    sex="F"
                    onValueChangeCallback={value =>
                        changeEditedMouseField(
                            'motherAnimalNumber',
                            value
                        )
                    }
                />
            );
        }

        if (column.name === 'fatherAnimalNumber') {
            return (
                <MouseAnimalNumberInput
                    editedMouse={editedMouse}
                    sex="M"
                    onValueChangeCallback={value =>
                        changeEditedMouseField(
                            'fatherAnimalNumber',
                            value
                        )
                    }
                />
            );
        }
        if (column.name === 'strainTransgenicLineId') {
            const hasNoParents =
                editedMouse.motherAnimalNumber == null &&
                editedMouse.fatherAnimalNumber == null;

            const canChangeStrain = hasNoParents &&
                (
                    editedMouse.id === null ||
                    (
                        activeMatingStatus?.mouseId === editedMouse.id &&
                        activeMatingStatus.exists === false
                    )
                );

            const lines = canChangeStrain
                ? strainTransgenicLines
                : (strainTransgenicLinesByStrainId[editedMouse.strainId] ?? []);
             return (
                <select
                    className="mice-select"
                    value={editedMouse.transgenicLineId}
                    onClick={event => event.stopPropagation()}
                    onChange={event =>
                        changeEditedMouseTransgenicLine(
                            Number(event.target.value)
                        )
                    }
                >
                    {lines.map(transgenicLine => (
                        <option
                            key={transgenicLine.id}
                            value={transgenicLine.id}
                        >
                            {transgenicLine.strainCode} — {transgenicLine.strainName} : {transgenicLine.name?? '—'}
                        </option>
                    ))}
                </select>
            );
        }
        if (column.name === 'sex') {
            return (
                <select
                    className="mice-select"
                    value={editedMouse.sex}
                    onClick={event => event.stopPropagation()}
                    onChange={event =>
                        changeEditedMouseField('sex', event.target.value)
                    }
                >
                    <option value="M">♂ M</option>
                    <option value="F">♀ F</option>
                </select>
            );
        }
        if (
            column.name === 'birthDate' ||
            column.name === 'deathDate'
        ) {
            return (
                <input
                    type="date"
                    max={todayAsInputDate()}
                    value={editedMouse[column.name] ?? ''}
                    onClick={event => event.stopPropagation()}
                    onChange={event =>
                        changeEditedMouseField(
                            column.name,
                            event.target.value
                        )
                    }
                />
            );
        }
        if (column.name === 'animalNumber') {
            return (
                <input
                    type="number"
                    min="1"
                    value={editedMouse.animalNumber}
                    onClick={event => event.stopPropagation()}
                    onChange={event =>
                        changeEditedMouseField(
                            'animalNumber',
                            event.target.value === ''
                                ? ''
                                : Number(event.target.value)
                        )
                    }
                />
            );
        }
        if (column.name === 'note') {
            return (
                <textarea
                    className="mice-note-editor"
                    value={editedMouse.note ?? ''}
                    rows={3}
                    onClick={event => event.stopPropagation()}
                    onChange={event =>
                        changeEditedMouseField(
                            'note',
                            event.target.value
                        )
                    }
                />
            );
        }

        return (
            <input
                value={editedMouse[column.name] ?? ''}
                onClick={event => event.stopPropagation()}
                onChange={event =>
                    changeEditedMouseField(
                        column.name,
                        event.target.value
                    )
                }
            />
        );
    }

    return (
        <section>

            <ErrorBanner
                message={error}
                fading={errorFading}
            />

            <div><h1 className="mice-title">Mice</h1>

                <details
                    className="column-selector"
                    onKeyDown={event => {
                        if (event.key === 'Escape') {
                            event.currentTarget.open = false;
                        }
                    }}
                >
                    <summary>Displayed columns</summary>

                    <div className="column-selector-menu">
                        {COLUMNS.map(column => (
                            <label key={column.name}>
                                <input
                                    type="checkbox"
                                    checked={selectedColumns.includes(column.name)}
                                    onChange={() => toggleColumn(column.name)}
                                    disabled={REQUIRED_COLUMNS.includes(column.name)}
                                />
                                {column.label}
                            </label>
                        ))}
                    </div>
                </details>
            </div>

            <div className="mice-table-scroll">
                <table className="mice-table">

                    <thead>
                    <tr>
                        <th className="id-column">
                            ID
                        </th>

                        {visibleColumns.map(column => (
                            <th
                                key={column.name}
                                className="mice-data-column"
                                onClick={() => handleSort(column.name)}
                            >
                                {column.label}
                                {sortIndicator(column.name)}
                            </th>
                        ))}
                    </tr>
                    </thead>

                    <tbody>
                    {mice.map(mouse => (
                        <tr
                            key={mouse.id}
                            className="clickable-row"
                            onClick={() => startEditingMouse(mouse)}
                        >
                            <td className="id-column">
                                {mouse.id}
                            </td>

                            {visibleColumns.map(column => (
                                <td key={column.name} className="mice-data-column">

                                    {editedMouse?.id === mouse.id
                                        ? renderEditableCell(column)
                                        : column.name === 'note'
                                            ? (
                                                <NoteCell value={displayValue(mouse, column.name)} />
                                            )
                                            : displayValue(mouse, column.name)
                                    }

                                </td>
                            ))}
                        </tr>
                    ))}
                    {isAddingMouse && (
                        <tr className="new-mouse-row">

                            <td className="id-column">
                                —
                            </td>

                            {visibleColumns.map(column => (
                                <td key={column.name}
                                    className={
                                        column.name === 'note'
                                            ? 'mice-data-column mice-note-cell'
                                            : 'mice-data-column'
                                    }
                                >
                                    {renderEditableCell(column)}
                                </td>
                            ))}

                        </tr>
                    )}
                    </tbody>

                </table>
            </div>
            <table className="mice-add-table">
                <tbody>

                {isEditingMouse ? (
                    <EditRecordActionsRow
                        canSave={editedMouseChanged && isAnimalNumberValid}
                        onSave={saveEditedMouse}
                        onDelete={deleteEditedMouse}
                        onCancel={clearEditedMouse}
                    />
                ) : (
                    <AddNewRecordRow
                        entityName="mouse"
                        onCreate={
                            isAddingMouse
                                ? acceptNewMouse
                                : startAddingMouse
                        }
                        acceptText={
                            isAddingMouse
                                ? (
                                    <>
                                        Click here to{' '}
                                        <span className="accept-text">
                            accept
                        </span>
                                        {' '}new mouse...
                                    </>
                                )
                                : null
                        }
                        cancelAction={
                            isAddingMouse
                                ? clearEditedMouse
                                : null
                        }
                        colSpan={1}
                    />
                )}
                </tbody>
            </table>
            <div className="pagination">

                <button
                    type="button"
                    disabled={page === 0}
                    onClick={() =>
                        setPage(current => current - 1)
                    }
                >
                    Previous
                </button>


                <span>
          Page {totalPages === 0 ? 0 : page + 1}
                    {' '}of{' '}
                    {totalPages}
                    {' — '}
                    {totalElements} mice
        </span>


                <button
                    type="button"
                    disabled={
                        totalPages === 0 ||
                        page >= totalPages - 1
                    }
                    onClick={() =>
                        setPage(current => current + 1)
                    }
                >
                    Next
                </button>

            </div>
            <WorkInProgressBar/>
        </section>
    );
}

export default MiceView;