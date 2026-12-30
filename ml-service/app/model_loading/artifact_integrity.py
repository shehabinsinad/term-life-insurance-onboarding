import hashlib

from pathlib import Path


HASH_CHUNK_SIZE = 1024 * 1024


def calculate_file_sha256(path: Path) -> str:
    """
    Calculates a file checksum using bounded memory.
    """

    digest = hashlib.sha256()

    with path.open("rb") as file:

        while chunk := file.read(HASH_CHUNK_SIZE):

            digest.update(chunk)

    return digest.hexdigest()


def verify_artifact_integrity(
    path: Path,
    expected_sha256: str,
    expected_size_bytes: int,
) -> None:
    """
    Verifies a model artifact before deserialization.
    """

    if not path.is_file():

        raise FileNotFoundError(
            "Model artifact is missing."
        )

    if path.stat().st_size != expected_size_bytes:

        raise ValueError(
            "Model artifact size mismatch."
        )

    actual_sha256 = calculate_file_sha256(
        path
    )

    if actual_sha256 != expected_sha256:

        raise ValueError(
            "Model artifact checksum mismatch."
        )