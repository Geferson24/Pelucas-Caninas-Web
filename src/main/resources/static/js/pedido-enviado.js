document.addEventListener("DOMContentLoaded", () => {
  const marker = document.getElementById("pedidoEnviado");
  if (!marker) return;
  const enviados = new Map(marker.dataset.carrito.split(",").map(par => par.split(":").map(Number)));
  const restantes = getCart().map(item => ({...item,cantidad:item.cantidad-(enviados.get(Number(item.id)) || 0)})).filter(item => item.cantidad>0);
  saveCart(restantes);
});
