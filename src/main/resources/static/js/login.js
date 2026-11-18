document.querySelectorAll(".login-password-toggle").forEach((passwordToggle) => {
  const passwordInput = document.getElementById(passwordToggle.getAttribute("aria-controls"));
  if (!passwordInput) return;
  const mostrarLabel = passwordToggle.getAttribute("aria-label");
  const ocultarLabel = mostrarLabel.replace("Mostrar", "Ocultar");
  passwordToggle.hidden = false;
  passwordToggle.addEventListener("click", () => {
    const mostrar = passwordInput.type === "password";
    passwordInput.type = mostrar ? "text" : "password";
    passwordToggle.setAttribute("aria-pressed", String(mostrar));
    passwordToggle.setAttribute(
      "aria-label",
      mostrar ? ocultarLabel : mostrarLabel,
    );
    passwordToggle.querySelector("i").className = mostrar
      ? "fa-regular fa-eye-slash"
      : "fa-regular fa-eye";
  });
});
