// One entry per microservice. Field: [name, label, input type]
export const services = {
  flights: { title: 'Flights', path: '/vols', key: 'numero', plus: ['reserver', 'Reserve seats'],
    minus: ['liberer', 'Release seats'], amount: 'nombre',
    fields: [['numero', 'Flight number'], ['origine', 'From'], ['destination', 'To'],
      ['dateDepart', 'Departure', 'date'], ['heureDepart', 'Time', 'time'], ['siegesDispo', 'Seats', 'number'], ['prix', 'Price (TND)', 'number']] },
  hotels: { title: 'Hotel rooms', path: '/chambres', query: '?size=100', key: 'id', plus: ['reserver', 'Reserve rooms'],
    minus: ['liberer', 'Release rooms'], amount: 'nombre',
    fields: [['hotel', 'Hotel'], ['ville', 'City'], ['etoiles', 'Stars', 'number'], ['type', 'Room type'], ['capacite', 'Capacity', 'number'],
      ['nombreDispo', 'Rooms', 'number'], ['prix', 'Price per night', 'number']] },
  accounts: { title: 'Accounts', path: '/comptes', key: 'numero', plus: ['depot', 'Deposit'],
    minus: ['retrait', 'Withdraw'], amount: 'montant',
    fields: [['numero', 'Account number'], ['proprietaire', 'Owner (user name)'], ['solde', 'Balance (TND)', 'number']] }
};
