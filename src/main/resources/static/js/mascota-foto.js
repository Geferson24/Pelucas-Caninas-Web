const photoInput = document.getElementById("foto");
const photoPreview = document.getElementById("petPhotoPreview");
const photoPlaceholder = document.getElementById("petPhotoPlaceholder");
const photoStatus = document.getElementById("foto-status");

if (photoInput && photoPreview && photoPlaceholder && photoStatus) {
  const original = photoPreview.getAttribute("src");
  let objectUrl;
  photoInput.addEventListener("change", () => {
    if (objectUrl) URL.revokeObjectURL(objectUrl);
    objectUrl = undefined;
    photoStatus.textContent = "";
    photoInput.setCustomValidity("");
    if (original) photoPreview.src = original;
    else photoPreview.removeAttribute("src");
    photoPreview.hidden = !original;
    photoPlaceholder.hidden = Boolean(original);
    const file = photoInput.files?.[0];
    if (!file) return;
    if (file.size > 5 * 1024 * 1024 || !["image/jpeg", "image/png"].includes(file.type)) {
      const error = "Elige una foto JPG o PNG de hasta 5 MB.";
      photoStatus.textContent = error;
      photoInput.setCustomValidity(error);
      return;
    }
    objectUrl = URL.createObjectURL(file);
    photoPreview.src = objectUrl;
    photoPreview.hidden = false;
    photoPlaceholder.hidden = true;
  });
  window.addEventListener("pagehide", (event) => { if (!event.persisted && objectUrl) URL.revokeObjectURL(objectUrl); });
}

// Si se perdió un archivo en disco, la tarjeta conserva su presentación sin foto.
document.querySelectorAll(".account-pet-cover img").forEach((image) => {
  const fallback = () => {
    image.hidden = true;
    const placeholder = image.parentElement.querySelector(".account-photo-placeholder");
    if (placeholder) placeholder.hidden = false;
  };
  image.addEventListener("error", fallback);
  if (image.complete && image.naturalWidth === 0) fallback();
});
