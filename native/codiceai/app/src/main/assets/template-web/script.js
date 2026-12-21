// Contatore di esempio: modifica pure questo file.
let conteggio = 0;
const elemento = document.getElementById("conteggio");
document.getElementById("pulsante").addEventListener("click", () => {
  conteggio++;
  elemento.textContent = conteggio;
});
