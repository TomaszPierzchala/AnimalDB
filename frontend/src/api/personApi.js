import { apiJson } from './apiClient';

const PERSON_API_URL =
  `${import.meta.env.VITE_API_URL}/api/persons`;

export function getPersons() {
  return apiJson(PERSON_API_URL);
}

export function createPerson(person) {
  return apiJson(PERSON_API_URL, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify(person)
  });
}

export function updatePerson(id, person) {
  return apiJson(`${PERSON_API_URL}/${id}`, {
    method: 'PUT',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify(person)
  });
}

export function deletePerson(id) {
  return apiJson(`${PERSON_API_URL}/${id}`, {
    method: 'DELETE'
  });
}
