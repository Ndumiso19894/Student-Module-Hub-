"""Configuration loading for the incremental renaming system."""
import json
import os

DEFAULT_CONFIG_PATH = os.path.join("Drive-Organisation", "config", "renaming_config.json")


class Config:
    def __init__(self, path=DEFAULT_CONFIG_PATH):
        self.path = path
        with open(path, encoding="utf-8") as fh:
            self.data = json.load(fh)
        self.config_dir = os.path.dirname(os.path.abspath(path))

    # -- convenience accessors -------------------------------------------------
    @property
    def root_id(self):
        return self.data["drive_root_id"]

    @property
    def separator(self):
        return self.data["naming_convention"]["separator"]

    @property
    def paths(self):
        return self.data["paths"]

    @property
    def exclusions(self):
        return self.data["exclusions"]

    @property
    def rules(self):
        return self.data["processing_rules"]

    @property
    def repo_root(self):
        """Repository root, derived from the configuration file location."""
        return os.path.dirname(os.path.dirname(self.config_dir))

    def config_path(self, key):
        """Absolute path for a configured location."""
        return os.path.join(self.repo_root, self.data["paths"][key])

    def relpath(self, key):
        return self.data["paths"][key]
