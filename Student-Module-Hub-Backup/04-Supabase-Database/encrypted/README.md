# Encrypted sensitive database exports

`supabase-sensitive-exports.tar.gz.enc` is an OpenSSL AES-256-CBC encrypted archive (PBKDF2,
600,000 iterations, random salt) created on 2026-12-02 UTC.

- Ciphertext SHA-256: `71ea1659a5725ab119b1540bbcec318ff53cccbc33cca50be43d5d40cb37d91d`
- Plaintext archive size: 69,709 bytes; encrypted size: 69,728 bytes.
- Decryption and integrity verification were performed locally before upload: the decrypted bytes
  matched the original archive and `tar -tzf` listed every expected member.
- The passphrase is **not** included in the backup. It must be held separately in a password manager
  or offline safe.

Contents and restore limitations are documented in the archive's `RESTORE_NOTES.md`. In summary:
Auth user records, the private cron shared secret, and the complete schema+data SQL file are inside.
User password hashes are not available and cannot be restored.

The unencrypted `04-Supabase-Database/` files contain the public schema, non-sensitive table data
and configuration metadata. `data.sql` deliberately excludes `drive_importer_cron_auth`; use the
encrypted `full-database.sql` when a complete logical restore is required.
