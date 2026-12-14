import {useEffect, useRef, useState} from 'react';
import {getParentCandidates} from '../api/miceApi';

function MouseAnimalNumberInput({
                                    value,
                                    strainId,
                                    sex,
                                    onValueChangeCallback
                                }) {
    const latestRequestId = useRef(0);
    const [candidates, setCandidates] = useState([]);

    useEffect(() => {
        loadCandidates(String(value ?? ''));

        return () => {
            latestRequestId.current++;
        };
    }, [strainId]);

    async function loadCandidates(text) {
        const requestId = ++latestRequestId.current;

        if (strainId == null) {
            setCandidates([]);
            return;
        }

        try {
            const data = await getParentCandidates(
                text,
                strainId,
                sex
            );

            if (requestId === latestRequestId.current) {
                setCandidates(data);
            }

        } catch {
            if (requestId === latestRequestId.current) {
                setCandidates([]);
            }
        }
    }

    async function handleChange(event) {
        const text = event.target.value;

        onValueChangeCallback(
            text === ''
                ? null
                : Number(text)
        );

        await loadCandidates(text);
    }

    return (
        <>
            <input
                type="number"
                value={value ?? ''}
                list={`parent-${sex}-candidates`}
                onClick={event => {
                    event.stopPropagation();
                    event.currentTarget.showPicker?.();
                }}
                onChange={handleChange}
            />

            <datalist id={`parent-${sex}-candidates`}>
                {candidates.map(candidate => (
                    <option
                        key={candidate.animalNumber}
                        value={candidate.animalNumber}
                    />
                ))}
            </datalist>
        </>
    );
}

export default MouseAnimalNumberInput;